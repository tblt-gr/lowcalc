package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.scan.ScannedProduct
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import java.util.concurrent.TimeUnit

/** A made-up code, under the GS1 prefix kept for examples. */
internal const val BARCODE = "9520000000004"
internal const val USER_AGENT = "LowCalc/9.8.7"

/** The client of the app, but allowed to reach the mock server, which speaks plain HTTP. */
internal fun testClient(): OkHttpClient =
    openFoodFactsClient().newBuilder().connectionSpecs(listOf(ConnectionSpec.CLEARTEXT)).build()

internal fun fixture(name: String): String = checkNotNull(OffServer::class.java.getResource("/off/$name")).readText()

/** An answer about [BARCODE] whose product has these JSON fields. */
internal fun answer(product: String): String = """{"code":"$BARCODE","status":1,"product":{$product}}"""

class OffServer : ExternalResource() {
    val web = MockWebServer()

    override fun before() = web.start()

    override fun after() = web.close()

    internal fun catalog(client: OkHttpClient = testClient()) = OpenFoodFactsCatalog(client, USER_AGENT, web.url("/"))

    /** Fails, rather than waits for ever, when nothing was asked. */
    internal fun takeRequest(): RecordedRequest {
        val request = web.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull("no request", request)
        return checkNotNull(request)
    }

    fun enqueue(
        body: String,
        code: Int = 200,
    ) = web.enqueue(MockResponse(code = code, body = body))

    fun lookUp(
        body: String,
        code: Int = 200,
        barcode: String = BARCODE,
    ): ProductLookup {
        enqueue(body, code)
        return runBlocking { catalog().lookUp(barcode) }
    }

    fun found(
        body: String,
        barcode: String = BARCODE,
    ): ScannedProduct {
        val result = lookUp(body, barcode = barcode)
        assertTrue("$result", result is ProductLookup.Found)
        return (result as ProductLookup.Found).product
    }
}
