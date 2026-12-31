package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import okhttp3.CookieJar
import okhttp3.Dns
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPOutputStream

/** What leaves the phone, and when it stops. */
@RunWith(RobolectricTestRunner::class)
class ProductRequestTest {
    @get:Rule
    val off = OffServer()

    @Test
    fun onlyTheProductAndTheAppAreNamed() {
        off.lookUp(fixture("found.json"))

        val request = off.takeRequest()
        assertEquals("GET", request.method)
        assertEquals(
            "/api/v2/product/$BARCODE.json" +
                "?fields=code,product_name,product_name_fr,quantity,product_quantity_unit,nutriments",
            request.target,
        )
        assertEquals(USER_AGENT, request.headers["User-Agent"])
        // Connection, host and compression are the protocol: no language, no model, no cookie.
        assertEquals(
            setOf("accept-encoding", "connection", "host", "user-agent"),
            request.headers
                .names()
                .map { it.lowercase() }
                .toSet(),
        )
        assertNull(request.body)
    }

    @Test
    fun aCookieIsNeverSentBack() {
        repeat(2) {
            off.web.enqueue(
                MockResponse
                    .Builder()
                    .addHeader("Set-Cookie", "session=1")
                    .body(fixture("found.json"))
                    .build(),
            )
            runBlocking { off.catalog().lookUp(BARCODE) }
        }

        off.takeRequest()
        assertNull(off.takeRequest().headers["Cookie"])
    }

    @Test
    fun theClientKeepsNothingAndSpeaksTlsOnly() {
        val client = openFoodFactsClient()

        assertNull(client.cache)
        assertEquals(CookieJar.NO_COOKIES, client.cookieJar)
        assertTrue(client.connectionSpecs.all { it.isTls })
        assertEquals("https://world.openfoodfacts.org/", OPEN_FOOD_FACTS.toString())
    }

    @Test
    fun aCompressedAnswerIsRead() {
        val compressed = Buffer()
        GZIPOutputStream(compressed.outputStream()).use { it.write(fixture("found.json").toByteArray()) }
        off.web.enqueue(
            MockResponse
                .Builder()
                .addHeader("Content-Encoding", "gzip")
                .body(compressed)
                .build(),
        )

        val result = runBlocking { off.catalog().lookUp(BARCODE) }

        assertEquals("Flocons d’essai", (result as ProductLookup.Found).product.name)
    }

    @Test
    fun aConnectionClosedSinceTheLastLookupDoesNotFailTheNextOne() {
        val closing =
            MockResponse.Builder().body(fixture("found.json")).onResponseEnd(SocketEffect.ShutdownConnection)
        off.web.enqueue(closing.build())
        off.enqueue(fixture("not-found.json"))
        val catalog = off.catalog()

        runBlocking {
            catalog.lookUp(BARCODE)
            delay(200)
            catalog.lookUp(BARCODE)
        }

        off.takeRequest()
        assertEquals(0, off.takeRequest().exchangeIndex)
    }

    @Test
    fun cancellingWhileWaitingForTheAnswerCancelsTheCall() =
        assertCancels(MockResponse.Builder().onResponseStart(SocketEffect.Stall))

    @Test
    fun cancellingWhileReadingTheAnswerCancelsTheCall() =
        assertCancels(MockResponse.Builder().body(answer("")).onResponseBody(SocketEffect.Stall))

    private fun assertCancels(response: MockResponse.Builder) {
        off.web.enqueue(response.build())
        val client = testClient()

        runBlocking {
            val lookup = launch(Dispatchers.Default) { off.catalog(client).lookUp(BARCODE) }
            off.takeRequest()
            delay(200)
            assertEquals(1, client.dispatcher.runningCallsCount())

            lookup.cancel()
            lookup.join()

            // Well before the ten seconds that would end the call anyway.
            repeat(100) { if (client.dispatcher.runningCallsCount() > 0) delay(20) }
            assertEquals(0, client.dispatcher.runningCallsCount())
        }
    }

    @Test
    fun lookupsCancelledWhileTheNameIsResolvedDoNotHoldUpTheNextOne() {
        val resolving = Semaphore(0)
        val never = CountDownLatch(1)
        val resolutions = AtomicInteger()
        val client =
            testClient()
                .newBuilder()
                .dns { host ->
                    if (resolutions.incrementAndGet() <= STUCK) {
                        resolving.release()
                        never.await()
                    }
                    Dns.SYSTEM.lookup(host)
                }.build()
        off.enqueue(fixture("found.json"))

        val result =
            runBlocking {
                repeat(STUCK) {
                    val lookup = launch(Dispatchers.Default) { off.catalog(client).lookUp(BARCODE) }
                    assertTrue("lookup $it", resolving.tryAcquire(5, TimeUnit.SECONDS))
                    lookup.cancelAndJoin()
                }
                off.catalog(client).lookUp(BARCODE)
            }
        never.countDown()

        assertTrue("$result", result is ProductLookup.Found)
    }
}

/** More than OkHttp runs at once for one host unless told otherwise. */
private const val STUCK = 8
