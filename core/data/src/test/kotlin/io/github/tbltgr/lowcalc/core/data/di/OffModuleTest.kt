package io.github.tbltgr.lowcalc.core.data.di

import io.github.tbltgr.lowcalc.core.data.off.BARCODE
import io.github.tbltgr.lowcalc.core.data.off.OPEN_FOOD_FACTS
import io.github.tbltgr.lowcalc.core.data.off.OffServer
import io.github.tbltgr.lowcalc.core.data.off.OpenFoodFactsCatalog
import io.github.tbltgr.lowcalc.core.data.off.fixture
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import okhttp3.ConnectionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OffModuleTest {
    @get:Rule
    val off = OffServer()

    @Test
    fun theAppGetsTheLookupWithItsOwnClientAndVersion() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName).versionName = "1.2.3"

        val provided = OffModule.productCatalog(context) as OpenFoodFactsCatalog

        assertEquals(OPEN_FOOD_FACTS, provided.server)
        assertTrue(provided.client.connectionSpecs.all { it.isTls })
        // The same client and User-Agent, sent to the mock server, which redirects.
        val cleartext =
            provided.client
                .newBuilder()
                .connectionSpecs(listOf(ConnectionSpec.CLEARTEXT))
                .build()
        val local = OpenFoodFactsCatalog(cleartext, provided.userAgent, off.web.url("/"))
        off.web.enqueue(
            MockResponse
                .Builder()
                .code(302)
                .addHeader("Location", "/elsewhere")
                .build(),
        )
        off.enqueue(fixture("found.json"))

        assertEquals(ProductLookup.Unavailable, runBlocking { local.lookUp(BARCODE) })
        assertEquals("LowCalc/1.2.3", off.web.takeRequest().headers["User-Agent"])
    }
}
