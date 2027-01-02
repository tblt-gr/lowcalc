package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SearchControlsTest {
    @get:Rule
    val compose = createComposeRule()

    private var query by mutableStateOf("")
    private var added = 0

    @Test
    fun typingReportsTheQueryAndTheClearButtonEmptiesIt() {
        show()
        compose.onNodeWithContentDescription("Effacer").assertDoesNotExist()
        compose.onNodeWithText("Rechercher").assertHeightIsAtLeast(48.dp)

        compose.onNode(hasSetTextAction()).performTextInput("pain")
        compose.waitForIdle()
        assertEquals("pain", query)
        compose.onNodeWithText("Rechercher").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Effacer")
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.waitForIdle()

        assertEquals("", query)
        compose.onNodeWithContentDescription("Effacer").assertDoesNotExist()
    }

    @Test
    fun aQuerySetByTheCallerIsShown() {
        show()

        compose.runOnIdle { query = "riz" }
        compose.waitForIdle()
        compose.onNodeWithText("riz").assertExists()
        compose.runOnIdle { query = "" }
        compose.waitForIdle()

        compose.onNodeWithText("riz").assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer").assertDoesNotExist()
    }

    // As with a state holder that answers after the next letter is typed.
    @Test
    fun aQueryGivenBackLateDoesNotUndoTheTyping() {
        val reported = mutableListOf<String>()
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                SearchField(query, { reported += it }, placeholder = "Rechercher", clearLabel = "Effacer")
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("r")
        compose.onNode(hasSetTextAction()).performTextInput("i")

        compose.runOnIdle { query = reported.first() }
        compose.waitForIdle()

        compose.onNodeWithText("ri").assertExists()
        assertEquals(listOf("r", "ri"), reported)
    }

    // A saved state too large for Android would end the app as it goes to the background.
    @Test
    fun aHugePasteIsCutAndWhatIsKeptStaysSmall() {
        val registry = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
        compose.setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                LowCalcTheme(darkTheme = false) {
                    SearchField(query, { query = it }, placeholder = "Rechercher", clearLabel = "Effacer")
                }
            }
        }

        compose.onNode(hasSetTextAction()).performTextInput("é".repeat(100_000))
        compose.waitForIdle()

        assertEquals("é".repeat(1_000), query)
        assertEquals(query, typed())
        val kept = compose.runOnIdle { registry.performSave().values.joinToString() }
        assertTrue("${kept.length} characters are kept", kept.length < 10_000)
        compose.onNodeWithContentDescription("Effacer").performClick()
        compose.waitForIdle()
        assertEquals("", query)
        assertEquals("", typed())
    }

    @Test
    fun theCutLeavesTheCaretAfterWhatIsTypedAndNeverHalvesACharacter() {
        show()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("a".repeat(999))
        field.performTextInputSelection(TextRange.Zero)

        field.performTextInput("é")
        compose.waitForIdle()

        assertEquals("é" + "a".repeat(999), query)
        assertEquals(
            TextRange(1),
            field.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange],
        )

        compose.runOnIdle { query = "" }
        compose.waitForIdle()
        // Its second half would be the 1001st.
        field.performTextInput("a".repeat(999) + "\uD83C\uDF5E")
        compose.waitForIdle()

        assertEquals("a".repeat(999), query)
    }

    private fun typed() =
        compose
            .onNode(hasSetTextAction())
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    @Test
    fun theAddButtonIsANamedTouchTarget() {
        show()

        compose
            .onNodeWithContentDescription("Ajouter un aliment")
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, added)
    }

    private fun show() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column {
                    SearchField(query, { query = it }, placeholder = "Rechercher", clearLabel = "Effacer")
                    AddButton("Ajouter un aliment", { added++ })
                }
            }
        }
    }
}
