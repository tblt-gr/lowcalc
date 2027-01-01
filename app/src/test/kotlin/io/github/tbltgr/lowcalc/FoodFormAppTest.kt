package io.github.tbltgr.lowcalc

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.open
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ADD = "Ajouter un aliment"
private const val NEW = "Nouvel aliment"
private const val EDIT = "Modifier un aliment"
private const val CODE = "3000000000017"
private const val TAKEN = "Ce code-barres est déjà celui de «\u00A0Pain\u00A0»."

private val Plain = listOf(265.0, 9.0, 49.0, 3.2, null, null, null, null)

/** The form in the real app: its routes, its view models and its database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormAppTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private val app = FoodFormDriver()
    private lateinit var navController: NavHostController

    @After
    fun close() {
        app.controller.closeAndDrain()
    }

    private fun onFoods() {
        app.launch()
        app.tap("Aliments")
    }

    /** As [LowCalcApp], with its controller at hand: nothing yet opens a form with a barcode. */
    private fun onRoute(route: String) {
        app.activity.runOnUiThread {
            app.activity.setContent {
                LowCalcTheme(darkTheme = false) {
                    val controller = rememberNavController()
                    navController = controller
                    AppNavHost(controller) { tab -> TabPage(tab, controller) }
                }
            }
        }
        app.settle()
        app.activity.runOnUiThread { navController.open(route) }
        app.settle()
    }

    private fun typeRequired() {
        app.type("Nom de l’aliment", "Riz")
        app.type("Énergie", "362")
        app.type("Protéines", "13")
        app.type("Glucides", "60")
        app.type("Lipides", "7")
    }

    private fun onTabs() = app.says("Réglages") && !app.says(NEW) && !app.says(EDIT)

    @Test
    fun aFoodAddedFromTheListIsStoredWithTheRestUnknownAndShowsInIt() {
        onFoods()

        app.tap(ADD)
        app.await(NEW)
        typeRequired()
        app.tap("Enregistrer")

        await("back on the list") { onTabs() && app.describes("Riz, ") }
        val row = foodRow(1)
        assertEquals(362.0.toRawBits(), row["energy"])
        assertEquals("MANUAL", row["origin"])
        listOf("barcode", "fiber", "salt", "sugar", "free_sugar", "archived_at").forEach { assertNull(it, row[it]) }
    }

    @Test
    fun savingAnUntouchedFoodLeavesItsRowAsItWas() {
        app.launch()
        val values = listOf(0.1 + 0.2, 1e-7, 100.0, 1.0 / 3, 0.0, 12.345678901234567, 0.3, 0.1 + 0.2)
        insertFood(1, "Pain", values, barcode = CODE)
        val before = foodRow(1)
        app.tap("Aliments")

        app.tap("Pain")
        app.await(EDIT)
        app.tap("Enregistrer")

        await("back on the list") { onTabs() }
        val after = foodRow(1)
        assertNotEquals(before["updated_at"], after["updated_at"])
        assertEquals(before - "updated_at", after - "updated_at")
    }

    // From the start, so that every screen is told the height of the keyboard.
    @Test
    fun theKeyboardResizesTheWindowOfTheApp() {
        app.launch()

        val info = app.activity.packageManager.getActivityInfo(app.activity.componentName, 0)

        @Suppress("DEPRECATION") // The mode that the test is about.
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            info.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
    }

    @Test
    fun backOnAChangedFormAsksBeforeItLeaves() {
        onFoods()
        app.tap(ADD)
        app.await(NEW)
        app.type("Nom de l’aliment", "Riz")

        app.back()
        app.await("Abandonner les changements\u00A0?")
        app.tap("Continuer")
        assertEquals("Riz", app.typed("Nom de l’aliment"))

        app.killAndRestart()
        app.await(NEW)
        app.back()
        app.tap("Abandonner")

        await("back on the list") { onTabs() }
        assertEquals(0L, foodCount())
    }

    @Test
    fun backOnAnUntouchedFormLeavesAtOnce() {
        onFoods()
        app.tap(ADD)
        app.await(NEW)

        app.back()

        await("back on the list") { onTabs() }
    }

    @Test
    fun whatWasTypedComesBackAfterARotationAndAfterTheProcessDied() {
        onFoods()
        app.tap(ADD)
        app.await(NEW)
        app.type("Nom de l’aliment", "Riz long")
        app.type("Protéines", "13,")
        app.tap("Enregistrer")
        app.await("Ce champ est obligatoire.")

        app.rotate()
        assertEquals("Riz long", app.typed("Nom de l’aliment"))
        app.killAndRestart()

        app.await(NEW)
        assertEquals("Riz long", app.typed("Nom de l’aliment"))
        assertEquals("13,", app.typed("Protéines"))
        assertTrue(app.says("Ce champ est obligatoire."))
        assertEquals(0L, foodCount())
    }

    @Test
    fun aFoodUsedByAMealKeepsItsBaseAndItsCopyTakesAnother() {
        app.launch()
        insertFood(1, "Pain", Plain)
        insertMealOf(1)
        val before = foodRow(1)
        app.tap("Aliments")
        app.tap("Pain")
        app.await("Un repas utilise cet aliment")

        app.tap("Créer une copie")
        app.tap("1\u00A0pièce")
        app.tap("Enregistrer")

        await("back on the list") { onTabs() && app.describes("Pain (copie), ") }
        assertEquals(before, foodRow(1))
        assertEquals("PIECE", foodRow(2)["base"])
        assertEquals("MANUAL", foodRow(2)["origin"])
    }

    @Test
    fun archivingFromTheFormReturnsToTheListWhichOffersToUndo() {
        app.launch()
        insertFood(1, "Pain", Plain)
        app.tap("Aliments")
        app.tap("Pain")
        app.await(EDIT)

        app.tap("Archiver")
        app.await("Archiver «\u00A0Pain\u00A0»\u00A0?")
        app.tap("Archiver")

        await("back on the list") { onTabs() && app.says("«\u00A0Pain\u00A0» archivé") }
        assertFalse(app.describes("Pain, "))
        app.tap("Annuler")
        await("the food is back") { app.describes("Pain, ") }
        assertNull(foodRow(1)["archived_at"])
        // Said once: another visit of the tab does not offer it again.
        app.tap("Journée")
        app.tap("Aliments")
        assertFalse(app.says("«\u00A0Pain\u00A0» archivé"))
    }

    @Test
    fun aTakenBarcodeOpensTheOtherFoodAboveAndItsArchivingIsNotOfferedToUndo() {
        app.launch()
        insertFood(1, "Pain", Plain, barcode = CODE)
        onRoute("foods/new?barcode=$CODE")
        app.await("Code-barres $CODE")
        typeRequired()
        app.tap("Enregistrer")
        app.await(TAKEN)
        assertEquals(1L, foodCount())

        app.tap("Ouvrir")
        app.await(EDIT)
        assertEquals("Pain", app.typed("Nom de l’aliment"))
        app.tap("Fermer")
        app.await(NEW)
        assertEquals("Riz", app.typed("Nom de l’aliment"))

        app.tap("Enregistrer")
        app.tap("Ouvrir")
        app.tap("Archiver")
        app.tap("Archiver")

        await("back on the form below") { app.says(NEW) && !app.says(EDIT) }
        assertEquals("Riz", app.typed("Nom de l’aliment"))
        assertEquals("362", app.typed("Énergie"))
        // The food is archived now: the barcode is still its own.
        app.tap("Enregistrer")
        app.await("Restaurer")
        // The list offers nothing once it shows: the archiving is long past.
        app.tap("Fermer")
        app.tap("Abandonner")
        await("back on the tabs") { onTabs() }
        app.tap("Aliments")
        assertFalse(app.says("«\u00A0Pain\u00A0» archivé"))
    }

    @Test
    fun anArchivedHolderOfTheBarcodeIsRestoredAndOpened() {
        app.launch()
        insertFood(1, "Pain", Plain, barcode = CODE, archived = true)
        onRoute("foods/new?barcode=$CODE")
        typeRequired()
        app.tap("Enregistrer")

        app.tap("Restaurer")

        app.await(EDIT)
        assertEquals("Pain", app.typed("Nom de l’aliment"))
        assertNull(foodRow(1)["archived_at"])
    }

    @Test
    fun theSameScreenForAnotherFoodIsAnotherScreen() {
        app.launch()
        insertFood(1, "Pain", Plain)
        insertFood(2, "Riz", Plain)
        onRoute("foods/1")

        app.activity.runOnUiThread { navController.open("foods/2") }
        app.settle()
        assertEquals("Riz", app.typed("Nom de l’aliment"))
        app.tap("Fermer")

        assertEquals("Pain", app.typed("Nom de l’aliment"))
    }
}
