package io.github.tbltgr.lowcalc

import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NEW = "Nouveau repas"
private const val EDIT = "Modifier un repas"
private const val NAME = "Nom du repas"
private const val QUANTITY = "Quantité, Pain"
private const val ARCHIVED = "«\u00A0Midi\u00A0» archivé"

private val Bread = listOf(265.0, 9.0, 49.0, 3.2, null, null, null, null)

/** The composer of a meal in the real app, from the list and back to it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class MealComposerAppTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private val app = FoodFormDriver()

    @After
    fun close() {
        app.controller.closeAndDrain()
    }

    private fun showMeals(withAMeal: Boolean = false) {
        app.launch()
        insertFood(1, "Pain", Bread)
        if (withAMeal) insertMealOf(1)
        app.tap("Repas")
    }

    private fun composeASnack() {
        app.tap("Créer un repas")
        app.await(NEW)
        app.type(NAME, "Goûter")
        app.tap("Aliment")
        app.tap("Pain")
        app.await(NEW)
        app.type(QUANTITY, "50")
    }

    private fun awaitListed(meal: String) = await("back on the list with $meal") { app.describes("$meal, ") }

    @Test
    fun aMealComposedFromThePlusButtonIsListed() {
        showMeals()
        composeASnack()

        app.tap("Enregistrer")

        awaitListed("Goûter")
        assertEquals(false, app.says(NEW))
    }

    @Test
    fun aMealOpenedFromTheListIsChanged() {
        showMeals(withAMeal = true)
        app.tap("Midi")
        app.await(EDIT)
        assertEquals("100", app.typed(QUANTITY))

        app.type(NAME, "Dîner")
        app.tap("Enregistrer")

        awaitListed("Dîner")
    }

    @Test
    fun aMealArchivedFromTheComposerIsOfferedBackByTheList() {
        showMeals(withAMeal = true)
        app.tap("Midi")
        app.await(EDIT)

        app.tap("Archiver")
        app.tap("Archiver")
        app.await(ARCHIVED)
        app.tap("Annuler")

        awaitListed("Midi")
    }

    @Test
    fun theMealBeingComposedSurvivesARotationAndTheDeathOfTheProcess() {
        showMeals()
        composeASnack()

        app.rotate()
        app.killAndRestart()

        app.await(NEW)
        assertEquals("Goûter", app.typed(NAME))
        assertEquals("50", app.typed(QUANTITY))
        app.tap("Enregistrer")
        awaitListed("Goûter")
    }

    @Test
    fun leavingAChangedMealAsksAndWritesNothing() {
        showMeals(withAMeal = true)
        app.tap("Midi")
        app.await(EDIT)
        app.type(NAME, "Dîner")

        app.back()
        app.await("Abandonner les changements\u00A0?")
        app.tap("Abandonner")

        awaitListed("Midi")
        assertEquals(false, app.describes("Dîner"))
    }
}
