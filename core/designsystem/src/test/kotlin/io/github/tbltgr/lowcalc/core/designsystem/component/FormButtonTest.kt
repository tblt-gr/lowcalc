package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The buttons of a form, and its sentence that is said. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FormButtonTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show() =
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column {
                    FormButton("Enregistrer", { calls += "save" }, kind = FormButtonKind.MAIN)
                    FormButton("Archiver", { calls += "archive" }, enabled = false)
                    CrossButton("Fermer", { calls += "close" })
                    SaidText("Un repas utilise cet aliment.")
                }
            }
        }

    @Test
    fun aButtonIsATouchTargetAndOneThatIsOffDoesNothing() {
        show()

        compose.onNodeWithText("Enregistrer").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Archiver").assertIsNotEnabled().performClick()

        assertEquals(listOf("save"), calls)
    }

    @Test
    fun aButtonWithAnIconIsNamedByItsLabelAlone() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FormButton("Aliment", { calls += "add" }, icon = R.drawable.ic_plus)
            }
        }

        compose.onNodeWithText("Aliment").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("add"), calls)
    }

    @Test
    fun theCrossIsANamedButtonAndATouchTarget() {
        show()

        compose
            .onNodeWithContentDescription("Fermer")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf("close"), calls)
    }

    @Test
    fun theSentenceIsAnnouncedAndCanBeGivenTheFocus() {
        show()
        val sentence = compose.onNodeWithText("Un repas utilise cet aliment.")

        sentence.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        sentence.performSemanticsAction(SemanticsActions.RequestFocus)

        sentence.assertIsFocused()
    }
}
