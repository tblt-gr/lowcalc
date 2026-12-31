package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.util.zip.GZIPOutputStream

/** What the user gets when the service answers, but not with a product. */
@RunWith(RobolectricTestRunner::class)
class ProductLookupTest {
    @get:Rule
    val off = OffServer()

    private fun lookUp() = runBlocking { off.catalog().lookUp(BARCODE) }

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

    @Test
    fun aCodeThatIsNoBarcodeIsNotAskedFor() {
        for (code in listOf("", "1234567", "952000000000004", "95200002?a=1", "../../95200002")) {
            assertEquals(code, ProductLookup.NotFound, runBlocking { off.catalog().lookUp(code) })
        }
        assertEquals(0, off.web.requestCount)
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
