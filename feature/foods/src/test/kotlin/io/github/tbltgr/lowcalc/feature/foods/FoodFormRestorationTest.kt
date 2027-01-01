package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ASK = "Archiver «\u00A0Riz\u00A0»\u00A0?"

/** A rotation keeps the view model; the death of the process leaves only what was saved. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormRestorationTest {
    @get:Rule
    val compose = createComposeRule()

    private val repository = FakeFormRepository(stored())
    private var handle = SavedStateHandle(mapOf("id" to 1L))
    private var viewModel by mutableStateOf(FoodFormViewModel(repository, FakeCatalog(), handle))
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun show() = restoration.setContent(foodForm({ viewModel }, FormCalls()))

    private fun rotate() = restoration.emulateSavedInstanceStateRestore()

    private fun killTheProcess() {
        compose.runOnIdle {
            handle = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
            viewModel = FoodFormViewModel(repository, FakeCatalog(), handle)
        }
        restoration.emulateSavedInstanceStateRestore()
    }

    private fun cursor(label: String) =
        compose.field(label).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    private fun typeInTheMiddle() {
        compose.type(PROTEIN, "1234")
        compose.field(PROTEIN).performClick()
        compose.field(PROTEIN).performSemanticsAction(SemanticsActions.SetSelection) { check(it(2, 2, false)) }
    }

    private fun assertTypingGoesOn() {
        assertEquals("1234", compose.field(PROTEIN).editableText())
        assertEquals(TextRange(2), cursor(PROTEIN))
        compose.field(PROTEIN).assertIsFocused()
        compose.field(PROTEIN).performTextInput("0")
        assertEquals("12034", compose.field(PROTEIN).editableText())
    }

    @Test
    fun aRotationKeepsTheTextTheCursorAndTheFocus() {
        show()
        typeInTheMiddle()

        rotate()

        assertTypingGoesOn()
    }

    @Test
    fun theDeathOfTheProcessKeepsTheTextTheCursorAndTheFocus() {
        show()
        typeInTheMiddle()

        killTheProcess()

        assertTypingGoesOn()
    }

    @Test
    fun theErrorsAndTheChoicesAreStillThere() {
        show()
        compose.type(ENERGY, "")
        compose.type(SUGAR, "0,")
        compose.onNodeWithText("Tout").performScrollTo().performClick()
        compose.onNodeWithText("100\u00A0ml").performScrollTo().performClick()
        compose.onNodeWithText(SAVE).performClick()

        killTheProcess()

        compose.onNodeWithText("Ce champ est obligatoire.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tout").assertIsSelected()
        compose.onNodeWithText("100\u00A0ml").assertIsSelected()
        assertEquals("0,", compose.field(SUGAR).editableText())
    }

    @Test
    fun theOpenSheetIsStillThere() {
        show()
        compose.onNodeWithText("Archiver").performScrollTo().performClick()

        rotate()
        compose.onNodeWithText(ASK).assertIsDisplayed()
        killTheProcess()

        compose.onNodeWithText(ASK).assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun theFocusGoesToAnErrorOfTheFreeSugarChoice() {
        show()
        compose.onNodeWithText("Tout").performScrollTo().performClick()

        compose.onNodeWithText(SAVE).performClick()

        compose
            .onNodeWithText("Indique le sucre total pour choisir «\u00A0Tout\u00A0».")
            .assertIsFocused()
            .assertIsDisplayed()
    }

    @Test
    fun theFocusGoesToTheLockFoundAtTheSave() {
        show()
        compose.onNodeWithText("1\u00A0pièce").performClick()
        repository.used += 1

        compose.onNodeWithText(SAVE).performClick()

        compose
            .onNodeWithText("Un repas utilise cet aliment", substring = true)
            .assertIsFocused()
            .assertIsDisplayed()
    }

    @Test
    fun theFocusGoesToATakenBarcodeAndToAnErrorFarBelow() {
        repository.rows[2] = stored(id = 2, name = "Pain", barcode = "3000000000017")
        handle = SavedStateHandle(mapOf("barcode" to "3000000000017"))
        viewModel = FoodFormViewModel(repository, FakeCatalog(), handle)
        show()
        compose.type(NAME, "Riz")
        listOf(ENERGY, PROTEIN, CARBS, FAT).forEach { compose.type(it, "1") }
        compose.onNodeWithText(SAVE).performClick()
        compose
            .onNodeWithText("Ce code-barres est déjà celui de «\u00A0Pain\u00A0».")
            .assertIsFocused()
            .assertIsDisplayed()

        compose.type(SUGAR, "x")
        compose.field(NAME).performScrollTo().performClick()
        compose.onNodeWithText(SAVE).performClick()

        compose.field(SUGAR).assertIsFocused().assertIsDisplayed()
        compose.onNodeWithText("Entre un nombre positif.").assertIsDisplayed()
    }
}
