package io.github.tbltgr.lowcalc.feature.foods

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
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

private const val CLEAR = "Effacer le choix"
private const val CODE = "3000000000017"

private val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

private val isSilent = SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion)

/** What TalkBack is told, and what it is offered to do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormAnnouncementsTest {
    @get:Rule
    val compose = createComposeRule()

    private var repository = FakeFormRepository(stored())
    private lateinit var view: View

    private fun show(
        id: Long? = null,
        barcode: String? = null,
    ) {
        val viewModel =
            FoodFormViewModel(repository, FakeCatalog(), SavedStateHandle(mapOf("id" to id, "barcode" to barcode)))
        val form = foodForm({ viewModel }, FormCalls())
        compose.setContent {
            view = LocalView.current
            form()
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    // The node that the accessibility service is given: a selected radio button has no click of its own.
    private fun SemanticsNodeInteraction.offered(): Map<String, Int> {
        compose.waitForIdle()
        val info = view.accessibilityNodeProvider.createAccessibilityNodeInfo(fetchSemanticsNode().id)
        return checkNotNull(info)
            .actionList
            .mapNotNull { action -> action.label?.let { it.toString() to action.id } }
            .toMap()
    }

    private fun SemanticsNodeInteraction.perform(label: String) {
        val action = offered().getValue(label)
        val id = fetchSemanticsNode().id
        compose.runOnUiThread { check(view.accessibilityNodeProvider.performAction(id, action, null)) }
        compose.waitForIdle()
    }

    @Test
    fun theChosenFreeSugarCanBeClearedByAnActionOfItsOwn() {
        show(id = 1)
        tap("Tout")

        compose.onNodeWithText("Tout").assertIsSelected().perform(CLEAR)

        compose.onNodeWithText("Tout").assertIsNotSelected()
    }

    @Test
    fun whatIsNotChosenAndTheBaseOfferNoSuchAction() {
        show(id = 1)
        tap("Tout")

        listOf("Aucun", "Valeur", "100\u00A0g").forEach {
            assertEquals(it, null, compose.onNodeWithText(it).offered()[CLEAR])
        }
    }

    @Test
    fun severalErrorsAtOnceEachNameTheirField() {
        show()
        tap("Tout")

        compose.onNodeWithText(SAVE).performClick()

        listOf(
            "$NAME\u00A0: Ce champ est obligatoire.",
            "$ENERGY\u00A0: Ce champ est obligatoire.",
            "$FAT\u00A0: Ce champ est obligatoire.",
            "Dont sucre libre\u00A0: Indique le sucre total pour choisir «\u00A0Tout\u00A0».",
        ).forEach { compose.onNodeWithContentDescription(it).assert(isAnnounced) }
    }

    @Test
    fun theWarningIsAnnouncedAsItAppearsAndNotAtEachDigit() {
        show(id = 1)
        compose.type(ENERGY, "9")
        val warning = compose.onNodeWithText("correspond pas", substring = true)
        warning.assert(isAnnounced)

        // One more digit of a macro: the energy they give changes.
        compose.field(PROTEIN).performTextInput("1")

        warning.assert(isSilent)
    }

    @Test
    fun theLockIsAnnounced() {
        repository.used += 1

        show(id = 1)

        compose.onNodeWithText("Un repas utilise", substring = true).assert(isAnnounced)
    }

    @Test
    fun theTakenBarcodeIsAnnounced() {
        repository = FakeFormRepository(stored(name = "Pain", barcode = CODE))
        show(barcode = CODE)
        compose.type(NAME, "Riz")
        listOf(ENERGY, PROTEIN, CARBS, FAT).forEach { compose.type(it, "1") }

        compose.onNodeWithText(SAVE).performClick()

        compose.onNodeWithText("déjà celui de", substring = true).assert(isAnnounced)
    }
}
