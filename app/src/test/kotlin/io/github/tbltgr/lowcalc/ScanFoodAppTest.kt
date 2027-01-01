package io.github.tbltgr.lowcalc

import android.content.pm.PackageManager
import androidx.activity.compose.setContent
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.foods.ScanResult
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.TABS
import io.github.tbltgr.lowcalc.navigation.foodsGraph
import io.github.tbltgr.lowcalc.navigation.open
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// What MEAL-003 is written against.
private const val ROUTE = "foods/scan"
private const val KEY = "scannedFoodId"

private const val KNOWN = "3000000000017"
private const val SHOP_LABEL = "2000000000008"
private const val NEW = "Nouvel aliment"
private const val EDIT = "Modifier un aliment"
private const val ARCHIVED_MESSAGE = "«\u00A0Pain\u00A0» archivé"

private val Complete = listOf(265.0, 9.0, 49.0, 3.2, null, null, null, null)
private val Incomplete = listOf(265.0, null, 49.0, 3.2, null, null, null, null)

/**
 * The scan in the real app. Only codes of stored foods and shop labels are read here: any other would be
 * looked up on the network.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ScanFoodAppTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private val app = FoodFormDriver()
    private val camera = FakeCamera()
    private lateinit var navController: NavHostController

    @After
    fun close() {
        app.controller.closeAndDrain()
    }

    /** As [LowCalcApp], with a fake camera for the foods. */
    private fun withTheFakeCamera() {
        app.activity.runOnUiThread {
            app.activity.setContent {
                LowCalcTheme(darkTheme = false) {
                    val controller = rememberNavController()
                    navController = controller
                    AppNavHost(controller, graphs = { foodsGraph(controller, camera) }) { tab ->
                        TabPage(tab, controller)
                    }
                }
            }
        }
        app.settle()
    }

    private fun open(route: String) {
        app.activity.runOnUiThread { navController.open(route) }
        app.settle()
    }

    private fun answer(result: ScanResult) {
        app.await("Fausse caméra")
        app.activity.runOnUiThread { camera.answer(result) }
        app.settle()
    }

    private fun read(code: String) = answer(ScanResult.Code(code))

    private fun onTabs() = app.says("Réglages") && !app.says(NEW) && !app.says(EDIT) && !app.says("Fausse caméra")

    /** The entry of the screen shown, which is the one the scan was opened from once it is closed. */
    private fun shown(): SavedStateHandle = checkNotNull(navController.currentBackStackEntry).savedStateHandle

    private fun scanned(): Long? = shown()[KEY]

    private fun scanFromTheTabs() {
        app.launch()
        insertFood(1, "Pain", Complete, barcode = KNOWN)
        withTheFakeCamera()
        open(ROUTE)
    }

    @Test
    fun aKnownCompleteFoodIsReturnedAtOnce() {
        scanFromTheTabs()

        read(KNOWN)

        await("back where the scan was asked") { onTabs() }
        assertEquals(1L, scanned())
    }

    @Test
    fun cancellingTheCameraPopsWithoutAValue() {
        scanFromTheTabs()

        answer(ScanResult.Cancelled)

        await("back where the scan was asked") { onTabs() }
        assertNull(scanned())
    }

    @Test
    fun backOnTheCameraPopsWithoutAValue() {
        scanFromTheTabs()
        app.await("Fausse caméra")

        app.back()

        await("back where the scan was asked") { onTabs() }
        assertNull(scanned())
    }

    @Test
    fun anIncompleteFoodIsReturnedOnceSaved() {
        app.launch()
        insertFood(1, "Pain", Incomplete, barcode = KNOWN)
        withTheFakeCamera()
        open(ROUTE)

        read(KNOWN)
        app.await(EDIT)
        app.type("Protéines", "9")
        app.tap("Enregistrer")

        await("back where the scan was asked") { onTabs() }
        assertEquals(1L, scanned())
    }

    @Test
    fun aFoodTypedAfterAShopLabelIsReturnedAndStoredWithoutIt() {
        app.launch()
        withTheFakeCamera()
        open(ROUTE)

        read(SHOP_LABEL)
        app.await("Étiquette de magasin")
        app.type("Nom de l’aliment", "Riz")
        app.type("Énergie", "362")
        app.type("Protéines", "13")
        app.type("Glucides", "60")
        app.type("Lipides", "7")
        app.tap("Enregistrer")

        await("back where the scan was asked") { onTabs() }
        assertEquals(1L, scanned())
        assertNull(foodRow(1)["barcode"])
    }

    // Above another form, as MEAL-003 will: the id is for that screen alone.
    @Test
    fun theIdGoesToTheScreenTheScanWasOpenedFrom() {
        app.launch()
        insertFood(1, "Pain", Complete, barcode = KNOWN)
        insertFood(2, "Riz", Complete)
        withTheFakeCamera()
        open("foods/2")
        open(ROUTE)

        read(KNOWN)

        await("back on the form below") { app.says(EDIT) && !app.says("Fausse caméra") }
        assertEquals("Riz", app.typed("Nom de l’aliment"))
        assertEquals(1L, scanned())
        assertNull(navController.getBackStackEntry(TABS).savedStateHandle.get<Long>(KEY))
    }

    @Test
    fun anArchivingInTheScanAboveAFormReturnsNothingAndIsNotOfferedToUndo() {
        app.launch()
        insertFood(1, "Pain", Incomplete, barcode = KNOWN)
        insertFood(2, "Riz", Complete)
        withTheFakeCamera()
        open("foods/2")
        open(ROUTE)
        read(KNOWN)
        app.await(EDIT)

        app.tap("Archiver")
        app.tap("Archiver")
        await("back on the form below") { app.says(EDIT) && app.typed("Nom de l’aliment") == "Riz" }
        assertNull(scanned())
        app.tap("Fermer")
        await("back on the tabs") { onTabs() }
        app.tap("Aliments")

        assertFalse(app.says(ARCHIVED_MESSAGE))
    }

    // The id is the answer of the whole scan: any other form only closes.
    @Test
    fun aNewFoodSavedFromTheTabsLeavesNoScannedId() {
        app.launch()
        withTheFakeCamera()
        open("foods/new")
        app.type("Nom de l’aliment", "Riz")
        app.type("Énergie", "362")
        app.type("Protéines", "13")
        app.type("Glucides", "60")
        app.type("Lipides", "7")

        app.tap("Enregistrer")

        await("back on the tabs") { onTabs() }
        assertNull(scanned())
        open(ROUTE)
        answer(ScanResult.Cancelled)
        await("back on the tabs") { onTabs() }
        assertNull(scanned())
    }

    @Test
    fun aStoredFoodSavedAboveAnotherFormLeavesNoScannedId() {
        app.launch()
        insertFood(1, "Pain", Complete)
        insertFood(2, "Riz", Complete)
        withTheFakeCamera()
        open("foods/2")
        open("foods/1")

        app.tap("Enregistrer")

        await("back on the form below") { app.says(EDIT) && app.typed("Nom de l’aliment") == "Riz" }
        assertNull(scanned())
    }

    // The camera of the app, its permission never answered: no image is read under the tests.
    @Test
    fun theCameraScreenOfTheAppSurvivesARotationAndTheDeathOfTheProcess() {
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>().packageManager)
            .setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
        app.launch()
        app.tap("Aliments")
        app.tap("Ajouter un aliment")
        app.await(NEW)
        app.type("Nom de l’aliment", "Riz")
        app.tap("Scanner le code-barres")
        app.await("Place le code-barres dans le cadre.")

        app.rotate()
        app.await("Place le code-barres dans le cadre.")
        app.killAndRestart()
        app.await("Place le code-barres dans le cadre.")
        app.tap("Fermer")

        app.await(NEW)
        assertEquals("Riz", app.typed("Nom de l’aliment"))
    }
}
