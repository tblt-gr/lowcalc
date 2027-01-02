package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val NOT_SAVED = "Le repas n’a pas pu être enregistré."

/** On a short screen, where the buttons scroll with the list, a new failure alone moves it. */
@Config(qualifiers = "+h360dp")
internal class ComposerFailureViewTest : ComposerRouteTest() {
    private fun failure() = compose.onNodeWithText(NOT_SAVED)

    private fun scrolled() =
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    // Without scrolling to the button, as a tap by the test would.
    private fun tapWhereItIs(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun scrollToTheTop() {
        compose.assertScrolls(SAVE_MEAL)
        field(MEAL_NAME).performScrollTo()
        compose.waitForIdle()
        failure().assertIsNotDisplayed()
    }

    // With [more] ingredients than the three of the breakfast.
    private fun failASaveThenGoBackUp(more: Int = 0) {
        show(id = 1)
        repeat(more) { onViewModel { scanned(Oats.id) } }
        rest()
        repository.writeFailure = IllegalStateException("disk is full")
        tapWhereItIs(SAVE_MEAL)
        failure().assertIsDisplayed()
        scrollToTheTop()
    }

    @Test
    fun comingBackFromThePickerLeavesTheListWhereItWas() {
        failASaveThenGoBackUp()
        val before = scrolled()

        tapWhereItIs("Aliment")
        rest()
        compose.onNodeWithContentDescription("Fermer").performClick()
        rest()

        assertEquals(before, scrolled())
    }

    @Test
    fun aRotationLeavesTheListWhereItWas() {
        failASaveThenGoBackUp()
        val before = scrolled()

        rotate()
        compose.waitForIdle()

        assertEquals(before, scrolled())
    }

    @Test
    fun aFoodPickedAfterAFailureIsInView() {
        // The buttons and the message then take most of the screen.
        RuntimeEnvironment.setFontScale(2f)
        failASaveThenGoBackUp(more = 4)
        tapWhereItIs("Aliment")
        rest()

        compose
            .onNode(
                hasContentDescription("Flocons d’avoine, ", substring = true) and hasClickAction(),
            ).performClick()
        rest()

        compose.assertInSight(compose.onAllNodes(hasText(OATS_QUANTITY)).onLast(), "the new quantity", keyboard = 0)
    }

    // No write that succeeds leaves the composer open, so the count is given to the screen by hand.
    @Test
    fun eachNewFailureIsBroughtIntoViewTheOneAfterASuccessToo() {
        var state by mutableStateOf(
            ComposerState(
                status = ComposerStatus.READY,
                name = "Goûter",
                lines = List(6) { ComposerLine(it.toLong(), Oats.id, Oats.base, "60") },
                foods = mapOf(Oats.id to Oats),
            ),
        )
        compose.setContent { LowCalcTheme(darkTheme = false) { ComposerScreen(state, ComposerActions()) } }

        fun count(failures: Int) {
            state = state.copy(failure = ComposerFailure.SAVE.takeIf { failures > 0 }, failures = failures)
            compose.waitForIdle()
        }

        listOf(1, 2).forEach {
            count(it)
            failure().assertIsDisplayed()
            scrollToTheTop()
        }
        count(0)

        count(1)

        failure().assertIsDisplayed()
    }
}
