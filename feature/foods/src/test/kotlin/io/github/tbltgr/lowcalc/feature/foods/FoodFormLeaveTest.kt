package io.github.tbltgr.lowcalc.feature.foods

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ASK = "Abandonner les changements\u00A0?"
private const val LOST = "Ils ne seront pas enregistrés."
private const val STAY = "Continuer"
private const val GIVE_UP = "Abandonner"
private const val UNSAVED = "Tes changements ne seront pas enregistrés."
private const val CODE = "3000000000017"

/** Leaving with changes, by the cross or by Back, asks first. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormLeaveTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val repository =
        FakeFormRepository(
            stored(
                values =
                    arrayOf(
                        Nutrient.ENERGY to 362.0,
                        Nutrient.PROTEIN to 13.0,
                        Nutrient.CARBS to 60.0,
                        Nutrient.FAT to 7.0,
                        Nutrient.SUGAR to 5.0,
                    ),
            ),
        )
    private val calls = FormCalls()
    private lateinit var handle: SavedStateHandle
    private var viewModel by mutableStateOf<FoodFormViewModel?>(null)
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun show(
        id: Long? = 1,
        barcode: String? = null,
    ) {
        handle = SavedStateHandle(mapOf("id" to id, "barcode" to barcode))
        viewModel = FoodFormViewModel(repository, FakeCatalog(), handle)
        restoration.setContent(foodForm({ checkNotNull(viewModel) }, calls))
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun cross() {
        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun assertAsks() {
        compose.onNodeWithText(ASK).assertIsDisplayed()
        compose.onNodeWithText(LOST).assertIsDisplayed()
        assertEquals(emptyList<String>(), calls.all)
    }

    private fun assertLeft() {
        compose.waitForIdle()
        compose.onNodeWithText(ASK).assertDoesNotExist()
        assertEquals(listOf("close"), calls.all)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun anUntouchedFoodIsLeftAtOnce() {
        show()

        cross()

        assertLeft()
    }

    @Test
    fun theCrossAsksAndContinuerKeepsWhatWasTyped() {
        show()
        compose.type(NAME, "Riz long")

        cross()
        assertAsks()
        compose.onNodeWithText(STAY).performClick()

        compose.onNodeWithText(ASK).assertDoesNotExist()
        assertEquals("Riz long", compose.field(NAME).editableText())
        assertEquals(emptyList<String>(), calls.all)
    }

    @Test
    fun backAsksTheSameAndAbandonnerLeavesWithoutWriting() {
        show()
        compose.type(ENERGY, "360")

        back()
        assertAsks()
        compose.onNodeWithText(GIVE_UP).performClick()

        assertLeft()
    }

    @Test
    fun aNewFoodWithOnlyABarcodeIsNoChange() {
        show(id = null, barcode = CODE)

        cross()

        assertLeft()
    }

    @Test
    fun whatWouldBeSavedTheSameIsNoChange() {
        show()
        compose.type(NAME, "  Riz ")
        compose.type(ENERGY, "36")
        compose.type(ENERGY, "362")
        compose.type("Fibres", "")
        tap("Valeur")
        compose.type("Dont sucre libre, Valeur", "2")
        tap("Valeur")

        cross()

        assertLeft()
    }

    @Test
    fun equivalentNumberAndEmptyValueLeaveWithoutQuestion() {
        show()
        compose.type(ENERGY, "362,0")
        tap("Valeur")

        cross()

        assertLeft()
    }

    @Test
    fun aTextThatIsNoNumberIsAChange() {
        show()
        compose.type("Fibres", ",")

        cross()

        assertAsks()
    }

    @Test
    fun aChosenBaseIsAChange() {
        show()
        tap("100\u00A0ml")

        cross()

        assertAsks()
    }

    @Test
    fun aChosenFreeSugarIsAChange() {
        show()
        tap("Aucun")

        cross()

        assertAsks()
    }

    @Test
    fun aCopyIsChangedFromTheStart() {
        repository.used += 1
        show()
        tap("Créer une copie")

        cross()

        assertAsks()
    }

    @Test
    fun theQuestionAndWhatWasOpenedSurviveARotationAndTheDeathOfTheProcess() {
        show()
        compose.type(NAME, "Riz long")
        cross()

        restoration.emulateSavedInstanceStateRestore()
        assertAsks()
        compose.runOnIdle {
            handle = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
            viewModel = FoodFormViewModel(repository, FakeCatalog(), handle)
        }
        restoration.emulateSavedInstanceStateRestore()
        assertAsks()

        // Typed back to what was opened, before the process died: nothing is asked.
        compose.onNodeWithText(STAY).performClick()
        compose.type(NAME, "Riz")
        cross()
        assertLeft()
    }

    @Test
    fun archivingAChangedFormSaysThatTheChangesAreLost() {
        show()
        compose.type(NAME, "Riz long")

        tap("Archiver")

        compose.onNodeWithText(UNSAVED, substring = true).assertIsDisplayed()
    }

    @Test
    fun archivingAnUntouchedOneDoesNot() {
        show()

        tap("Archiver")

        compose.onNodeWithText("Il disparaît de tes aliments", substring = true).assertIsDisplayed()
        compose.onNodeWithText(UNSAVED, substring = true).assertDoesNotExist()
    }

    @Test
    fun whileItIsSavedTheFormIsNeitherClosedNorLeftByBack() {
        val gate = CompletableDeferred<Unit>()
        repository.writeGate = gate
        show()
        compose.type(NAME, "Riz long")
        compose.onNodeWithText(SAVE).performClick()

        cross()
        back()

        compose.onNodeWithText(ASK).assertDoesNotExist()
        assertEquals(emptyList<String>(), calls.all)
        gate.complete(Unit)
        compose.waitForIdle()
        assertEquals(listOf("close"), calls.all)
        assertEquals("Riz long", repository.rows.getValue(1).name)
    }
}
