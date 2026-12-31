package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.DataInputStream
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import javax.net.SocketFactory
import kotlin.concurrent.thread

/** What the user gets when the service is not reached, or says nothing. */
@RunWith(RobolectricTestRunner::class)
class ProductNetworkTest {
    @get:Rule
    val off = OffServer()

    private fun lookUp(client: OkHttpClient = testClient()) = runBlocking { off.catalog(client).lookUp(BARCODE) }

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

    @Test
    fun aConnectionClosedWithoutAnAnswerIsUnavailable() {
        val closed = MockResponse.Builder().onResponseStart(SocketEffect.ShutdownConnection)

        off.web.enqueue(closed.build())

        assertEquals(ProductLookup.Unavailable, lookUp())
    }

    /** The name resolves to both loopback addresses, as a host that has an IPv6 and an IPv4 address. */
    private fun twoAddresses(
        client: OkHttpClient,
        first: String,
        second: String,
    ) = client
        .newBuilder()
        .dns { listOf(InetAddress.getByName(first), InetAddress.getByName(second)) }
        .build()

    private fun lookUpOverTls(
        client: OkHttpClient,
        port: Int,
    ) = runBlocking {
        OpenFoodFactsCatalog(client, USER_AGENT, "https://localhost:$port/".toHttpUrl()).lookUp(BARCODE)
    }

    @Test
    fun aTlsFailureOnOneAddressOfTwoIsUnavailable() {
        for (listening in listOf("127.0.0.1", "::1")) {
            for ((first, second) in listOf("::1" to "127.0.0.1", "127.0.0.1" to "::1")) {
                // Nothing listens on the other address: its connection is refused.
                ServerSocket(0, 1, InetAddress.getByName(listening)).use { server ->
                    val refusing = refuseHandshake(server)
                    val client = twoAddresses(openFoodFactsClient(), first, second)

                    val result = lookUpOverTls(client, server.localPort)

                    assertEquals("$listening, $first first", ProductLookup.Unavailable, result)
                    refusing.join()
                }
            }
        }
    }

    @Test
    fun aConnectionRefusedOnEveryAddressIsOffline() {
        val port = ServerSocket(0).use { it.localPort }
        val client = twoAddresses(openFoodFactsClient(), "::1", "127.0.0.1")

        assertEquals(ProductLookup.Offline, lookUpOverTls(client, port))
    }

    @Test
    fun aResetConnectionIsUnavailable() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val resetting =
                thread {
                    server.accept().use { socket ->
                        val _ = socket.getInputStream().read()
                        // Closes with a reset instead of an orderly end.
                        socket.setSoLinger(true, 0)
                    }
                }
            val url = "http://127.0.0.1:${server.localPort}/".toHttpUrl()

            val result = runBlocking { OpenFoodFactsCatalog(testClient(), USER_AGENT, url).lookUp(BARCODE) }

            assertEquals(ProductLookup.Unavailable, result)
            resetting.join()
        }
    }
}
