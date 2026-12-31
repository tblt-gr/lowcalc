package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.DataInputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.zip.GZIPOutputStream
import javax.net.SocketFactory
import kotlin.concurrent.thread

/** What the user gets when the product cannot be read. */
@RunWith(RobolectricTestRunner::class)
class ProductLookupTest {
    @get:Rule
    val off = OffServer()

    private fun lookUp(client: OkHttpClient = testClient()) = runBlocking { off.catalog(client).lookUp(BARCODE) }

    private fun lookUp(response: MockResponse.Builder): ProductLookup {
        off.web.enqueue(response.build())
        return lookUp()
    }

    /** A second request would find the product. */
    private fun answerThenFound(first: MockResponse) {
        val found = MockResponse(body = fixture("found.json"))
        var next = first
        off.web.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest) = next.also { next = found }
            }
    }

    private fun failingSocket(failure: SocketException) =
        object : SocketFactory() {
            override fun createSocket(): Socket =
                object : Socket() {
                    override fun connect(
                        endpoint: SocketAddress?,
                        timeout: Int,
                    ) = throw failure
                }

            override fun createSocket(
                host: String?,
                port: Int,
            ) = throw failure

            override fun createSocket(
                host: String?,
                port: Int,
                localHost: InetAddress?,
                localPort: Int,
            ) = throw failure

            override fun createSocket(
                host: InetAddress?,
                port: Int,
            ) = throw failure

            override fun createSocket(
                address: InetAddress?,
                port: Int,
                localAddress: InetAddress?,
                localPort: Int,
            ) = throw failure
        }

    @Test
    fun aCodeThatIsNoBarcodeIsNotAskedFor() {
        for (code in listOf("", "1234567", "952000000000004", "95200002?a=1", "../../95200002")) {
            assertEquals(code, ProductLookup.NotFound, runBlocking { off.catalog().lookUp(code) })
        }
        assertEquals(0, off.web.requestCount)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun noAnswerWithinTenSecondsIsATimeout() =
        runTest {
            off.web.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

            val result = off.catalog().lookUp(BARCODE)

            assertEquals(ProductLookup.TimedOut, result)
            assertEquals(10_000, currentTime)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aBodyThatNeverEndsIsATimeout() =
        runTest {
            off.web.enqueue(
                MockResponse
                    .Builder()
                    .body(answer(""))
                    .onResponseBody(SocketEffect.Stall)
                    .build(),
            )

            val result = off.catalog().lookUp(BARCODE)

            assertEquals(ProductLookup.TimedOut, result)
            assertEquals(10_000, currentTime)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aNameThatIsStillBeingResolvedAfterTenSecondsIsATimeout() =
        runTest {
            val never = CountDownLatch(1)
            val stuck =
                testClient()
                    .newBuilder()
                    .dns {
                        never.await()
                        throw UnknownHostException(it)
                    }.build()

            val result = off.catalog(stuck).lookUp(BARCODE)
            never.countDown()

            assertEquals(ProductLookup.TimedOut, result)
            assertEquals(10_000, currentTime)
        }

    @Test
    fun aSocketThatTimesOutIsATimeout() {
        off.web.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        val impatient = testClient().newBuilder().readTimeout(java.time.Duration.ofMillis(200)).build()

        assertEquals(ProductLookup.TimedOut, lookUp(impatient))
    }

    @Test
    fun aNameThatCannotBeResolvedIsOffline() {
        val noDns = testClient().newBuilder().dns { throw UnknownHostException(it) }.build()

        assertEquals(ProductLookup.Offline, lookUp(noDns))
    }

    @Test
    fun noRouteOrNoNetworkIsOffline() {
        for (failure in listOf(NoRouteToHostException("No route"), SocketException("Network is unreachable"))) {
            val client = testClient().newBuilder().socketFactory(failingSocket(failure)).build()

            assertEquals(failure.message, ProductLookup.Offline, lookUp(client))
        }
    }

    @Test
    fun aRefusedConnectionIsOffline() {
        val catalog = off.catalog()
        off.web.close()

        assertEquals(ProductLookup.Offline, runBlocking { catalog.lookUp(BARCODE) })
    }

    /** Answers the first message of a TLS handshake with a fatal alert, "handshake_failure". */
    private fun refuseHandshake(server: ServerSocket) =
        thread {
            server.accept().use { socket ->
                val input = DataInputStream(socket.getInputStream())
                // The record header: a type, a version, then the length of what must be read before closing.
                input.readFully(ByteArray(3))
                input.readFully(ByteArray(input.readUnsignedShort()))
                socket.getOutputStream().write(byteArrayOf(0x15, 0x03, 0x03, 0x00, 0x02, 0x02, 0x28))
                socket.shutdownOutput()
                // Read on until the client closes, so that closing first does not reset the connection.
                val _ = input.readBytes()
            }
        }

    @Test
    fun aSecureConnectionThatCannotBeMadeIsUnavailable() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val refusing = refuseHandshake(server)
            // The address, not "localhost", which may resolve first to one where nothing listens.
            val url =
                HttpUrl
                    .Builder()
                    .scheme("https")
                    .host(checkNotNull(server.inetAddress.hostAddress))
                    .port(server.localPort)
                    .build()
            val catalog = OpenFoodFactsCatalog(openFoodFactsClient(), USER_AGENT, url)

            assertEquals(ProductLookup.Unavailable, runBlocking { catalog.lookUp(BARCODE) })
            refusing.join()
        }
    }

    @Test
    fun aConnectionClosedWithoutAnAnswerIsUnavailable() {
        val closed = MockResponse.Builder().onResponseStart(SocketEffect.ShutdownConnection)

        assertEquals(ProductLookup.Unavailable, lookUp(closed))
    }

    @Test
    fun anHttpErrorIsUnavailable() {
        for (code in listOf(204, 400, 403, 429, 500, 502, 503)) {
            assertEquals("$code", ProductLookup.Unavailable, off.lookUp("", code))
        }
        assertEquals(ProductLookup.Unavailable, off.lookUp(fixture("found.json"), 500))
        assertEquals(ProductLookup.Unavailable, off.lookUp("<html>Not Found</html>", 404))
        assertEquals(ProductLookup.Unavailable, off.lookUp(fixture("found.json"), 404))
    }

    @Test
    fun aRedirectionIsNotFollowed() {
        for (code in listOf(301, 302, 307, 308)) {
            answerThenFound(
                MockResponse
                    .Builder()
                    .code(code)
                    .addHeader("Location", "/elsewhere")
                    .build(),
            )

            assertEquals("$code", ProductLookup.Unavailable, lookUp())
        }
        assertEquals(4, off.web.requestCount)
    }

    @Test
    fun nothingIsAskedTwice() {
        for (code in listOf(408, 503)) {
            answerThenFound(
                MockResponse
                    .Builder()
                    .code(code)
                    .addHeader("Retry-After", "0")
                    .build(),
            )

            assertEquals("$code", ProductLookup.Unavailable, lookUp())
        }
        assertEquals(2, off.web.requestCount)
    }

    @Test
    fun aTruncatedBodyIsInvalid() {
        val whole = fixture("found.json")
        val cut = MockResponse.Builder().body(whole.dropLast(40))

        assertEquals(ProductLookup.InvalidResponse, lookUp(cut))
    }

    @Test
    fun aConnectionLostInTheBodyIsInvalid() {
        val lost =
            MockResponse.Builder().body(fixture("found.json")).onResponseBody(SocketEffect.ShutdownConnection)

        assertEquals(ProductLookup.InvalidResponse, lookUp(lost))
    }

    @Test
    fun anAnswerTooLargeIsInvalid() {
        val padding = "a".repeat(1 shl 20)

        assertEquals(ProductLookup.InvalidResponse, off.lookUp(answer(""""product_name":"$padding"""")))
    }

    @Test
    fun theBoundIsOnTheAnswerOnceDecompressed() {
        val compressed = Buffer()
        val large = answer(""""product_name":"${"a".repeat(1 shl 20)}"""")
        GZIPOutputStream(compressed.outputStream()).use { it.write(large.toByteArray()) }
        assertTrue("${compressed.size}", compressed.size < 10_000)
        val response = MockResponse.Builder().addHeader("Content-Encoding", "gzip").body(compressed)

        assertEquals(ProductLookup.InvalidResponse, lookUp(response))
    }
}
