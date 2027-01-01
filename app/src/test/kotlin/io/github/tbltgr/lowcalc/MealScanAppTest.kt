package io.github.tbltgr.lowcalc

import android.content.pm.PackageManager
import androidx.activity.compose.setContent
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.foods.ScanResult
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.foodsGraph
import io.github.tbltgr.lowcalc.navigation.mealsGraph
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val CODE = "3000000000017"
private const val NEW = "Nouveau repas"
private const val NAME = "Nom du repas"
private const val QUANTITY = "Quantité, Pain"
private const val CAMERA = "Fausse caméra"
private const val AIM = "Place le code-barres dans le cadre."

private val Bread = listOf(265.0, 9.0, 49.0, 3.2, null, null, null, null)

/** The scan from the composer of a meal, in the real app. Only the code of a stored food is read. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class MealScanAppTest {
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
                    AppNavHost(
                        controller,
                        graphs = {
                            foodsGraph(controller, camera)
                            mealsGraph(controller)
                        },
                    ) { tab -> TabPage(tab, controller) }
                }
            }
        }
        app.settle()
    }

    private fun startANewMeal() {
        app.tap("Repas")
        app.tap("Créer un repas")
        app.await(NEW)
        app.type(NAME, "Goûter")
    }

    private fun composeWithTheFakeCamera() {
        app.launch()
        insertFood(1, "Pain", Bread, barcode = CODE)
        withTheFakeCamera()
        startANewMeal()
    }

    private fun scanAndAnswer(result: ScanResult) {
        app.tap("Scanner")
        app.await(CAMERA)
        app.activity.runOnUiThread { camera.answer(result) }
        app.settle()
        await("back on the composer") { app.says(NEW) && !app.says(CAMERA) }
    }

    private fun scannedLeft(): Long? =
        checkNotNull(navController.currentBackStackEntry).savedStateHandle.get<Long>("scannedFoodId")

    @Test
    fun aScannedFoodIsAddedToTheMealAndTaken() {
        composeWithTheFakeCamera()

        scanAndAnswer(ScanResult.Code(CODE))

        await("the food in the meal") { app.describes("Pain, ") }
        assertEquals("100", app.typed(QUANTITY))
        assertEquals("Goûter", app.typed(NAME))
        assertNull(scannedLeft())
    }

    @Test
    fun aScanGivenUpLeavesTheMealAsItWas() {
        composeWithTheFakeCamera()

        scanAndAnswer(ScanResult.Cancelled)

        assertEquals("Goûter", app.typed(NAME))
        assertEquals(false, app.describes("Pain, "))
    }

    // The camera of the app, its permission never answered: no image is read under the tests.
    @Test
    fun theMealSurvivesTheDeathOfTheProcessUnderTheCamera() {
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>().packageManager)
            .setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
        app.launch()
        insertFood(1, "Pain", Bread)
        startANewMeal()
        app.tap("Aliment")
        app.tap("Pain")
        app.await(NEW)
        app.type(QUANTITY, "40")
        app.tap("Scanner")
        app.await(AIM)

        app.killAndRestart()
        app.await(AIM)
        app.tap("Fermer")

        app.await(NEW)
        assertEquals("Goûter", app.typed(NAME))
        assertEquals("40", app.typed(QUANTITY))
    }
}
