package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Test
import org.robolectric.RuntimeEnvironment

// The density of the tests, xhdpi.
private const val PIXELS_PER_DP = 2

// Four touch targets: the least the list is left with while the header and the buttons stay in place.
private const val LEAST_LIST = 4 * 48 * PIXELS_PER_DP

/** The header and the buttons stay in place while the list keeps room enough, and scroll with it otherwise. */
internal class ComposerFooterTest : ComposerRouteTest() {
    private fun list() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    // The keyboard that leaves the list [room] pixels between the header and the buttons.
    private fun leaveTheList(room: Int) {
        show(id = 1)
        val whole = list().fetchSemanticsNode().size.height
        compose.raiseKeyboard(view, whole - room)
    }

    @Test
    fun justEnoughRoomKeepsTheButtonsInPlace() {
        leaveTheList(LEAST_LIST + PIXELS_PER_DP)

        compose.assertInPlace(SAVE_MEAL)
        compose.assertInPlace("Aliment")
        compose.assertInPlace("Modifier un repas")
    }

    @Test
    fun aRoomJustTooSmallScrollsThemWithTheList() {
        leaveTheList(LEAST_LIST - PIXELS_PER_DP)

        compose.assertScrolls(SAVE_MEAL)
        compose.assertScrolls("Aliment")
        compose.assertScrolls("Modifier un repas")
    }

    // 320 dp wide, twice the text size and 448 dp above the keyboard: the header and the buttons take most of it.
    @Test
    fun onANarrowScreenTheErrorAndAFailedSaveAreSeenWhole() {
        RuntimeEnvironment.setFontScale(2f)
        RuntimeEnvironment.setQualifiers("+w320dp-h740dp")
        show(id = 1)
        val keyboard = (740 - 448) * PIXELS_PER_DP
        field(MILK_QUANTITY).performScrollTo()
        field(MILK_QUANTITY).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.raiseKeyboard(view, keyboard)
        repository.writeFailure = IllegalStateException("disk is full")

        save()

        val failure = compose.onNodeWithText("Le repas n’a pas pu être enregistré.")
        failure.assertIsDisplayed()
        compose.assertInSight(failure, "the failure", keyboard)

        field(MILK_QUANTITY).performScrollTo()
        type(MILK_QUANTITY, "0")
        save()

        val error = compose.onNodeWithText("Entre une quantité supérieure à 0.", useUnmergedTree = true)
        compose.assertInSight(field(MILK_QUANTITY), MILK_QUANTITY, keyboard)
        compose.assertInSight(error, "the error", keyboard)
    }

    private fun save() {
        compose.onNodeWithText(SAVE_MEAL).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
