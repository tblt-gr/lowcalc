package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val SAVED = "Sauvegarde enregistrée."

/** How long the end of an export or a restore is said. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class DataRouteMessageTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen by lazy { DataRouteHost(compose) }

    private fun export() {
        screen.documents.put("")
        compose.runOnIdle { screen.viewModel.export(PICKED_DOCUMENT) }
        compose.waitForIdle()
    }

    @Test
    fun aMessageSeenIsNotSaidAgainOnceTheScreenWasLeft() {
        screen.show()
        export()
        screen.says(SAVED)

        screen.leaveAndReturn()

        screen.saysNot(SAVED)
    }

    @Test
    fun aResultThatArrivesWhileAwayIsSaidOnceOnReturn() {
        screen.backups.exportGate = CompletableDeferred()
        screen.show()
        export()
        compose.runOnIdle { screen.onScreen = false }

        compose.runOnIdle { screen.backups.exportGate?.complete(Unit) }
        compose.runOnIdle { screen.onScreen = true }

        screen.says(SAVED)
        screen.leaveAndReturn()
        screen.saysNot(SAVED)
    }

    @Test
    fun aResultOnlyPartlyInViewIsStillThereOnReturn() {
        screen.aside = 200.dp
        screen.show()
        export()
        compose.onNodeWithText(SAVED).assertIsDisplayed()

        screen.leaveAndReturn()

        compose.onNodeWithText(SAVED).assertExists()
    }

    // At large text on a short screen, a result can be taller than what scrolls.
    @Test
    fun aResultTallerThanTheScreenIsSeenOnceItFillsIt() {
        screen.room = 12.dp
        screen.show()
        export()

        screen.leaveAndReturn()

        screen.saysNot(SAVED)
    }

    @Test
    fun aRotationKeepsTheMessageAndDoesNotScrollBackToIt() {
        screen.above = 900.dp
        screen.show()
        export()
        // Brought into view when it came.
        screen.says(SAVED)
        compose.onNodeWithTag(TOP).performScrollTo()
        compose.onNodeWithText(SAVED).assertIsNotDisplayed()

        screen.rotate()

        compose.onNodeWithText(SAVED).assertExists().assertIsNotDisplayed()
    }
}
