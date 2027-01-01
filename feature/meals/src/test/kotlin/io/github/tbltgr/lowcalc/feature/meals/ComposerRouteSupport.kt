package io.github.tbltgr.lowcalc.feature.meals

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal const val MEAL_NAME = "Nom du repas"
internal const val SAVE_MEAL = "Enregistrer"
internal const val OATS_QUANTITY = "Quantité, Flocons d’avoine"
internal const val MILK_QUANTITY = "Quantité, Lait demi-écrémé"
internal const val EGG_QUANTITY = "Quantité, Œuf"
internal const val LEAVE_TITLE = "Abandonner les changements\u00A0?"

// Longer than a double tap: what a touch waits for after the picker opens or closes.
private const val AT_REST_MILLIS = 400L

/** The composer route over foods and meals in memory, driven as the user would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
internal abstract class ComposerRouteTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected val foods = foodsOf()
    protected val repository = FakeSavedMealRepository(Breakfast)

    /** What the composer asked of the app. */
    protected val calls = mutableListOf<String>()

    protected lateinit var view: View

    /** The food a scan left for the composer, until the composer takes it. */
    protected var scanned by mutableStateOf<Long?>(null)
    private lateinit var handle: SavedStateHandle
    private lateinit var pickerHandle: SavedStateHandle
    private var viewModel by mutableStateOf<ComposerViewModel?>(null)
    private var picker by mutableStateOf<FoodPickerViewModel?>(null)
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun newViewModel() = ComposerViewModel(repository, foods, handle)

    /** The composer of a new meal, or of the meal [id]. */
    protected fun show(
        id: Long? = null,
        dark: Boolean = false,
    ) {
        handle = SavedStateHandle(id?.let { mapOf("id" to it) }.orEmpty())
        pickerHandle = SavedStateHandle()
        viewModel = newViewModel()
        picker = FoodPickerViewModel(foods, pickerHandle)
        restoration.setContent {
            view = LocalView.current
            LowCalcTheme(dark) {
                ComposerRoute(
                    onClose = { calls += "close" },
                    onArchive = { calls += "archived ${it.id} ${it.name}" },
                    viewModel = checkNotNull(viewModel),
                    picker = checkNotNull(picker),
                    scanned = scanned,
                    onScanTake = {
                        calls += "taken $scanned"
                        scanned = null
                    },
                    onScan = { calls += "scan" },
                )
            }
        }
        compose.waitForIdle()
    }

    protected fun rotate() = restoration.emulateSavedInstanceStateRestore()

    /** Only what was saved comes back. */
    protected fun killTheProcess() {
        compose.runOnIdle {
            handle = handle.restored()
            pickerHandle = pickerHandle.restored()
            viewModel = newViewModel()
            picker = FoodPickerViewModel(foods, pickerHandle)
        }
        restoration.emulateSavedInstanceStateRestore()
    }

    protected fun onViewModel(action: ComposerViewModel.() -> Unit) {
        compose.runOnUiThread { checkNotNull(viewModel).action() }
        compose.waitForIdle()
    }

    protected fun rest() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(AT_REST_MILLIS)
        compose.waitForIdle()
    }

    /** The field whose label, or what TalkBack reads in its place, is [label]. */
    protected fun field(label: String): SemanticsNodeInteraction = compose.onNode(hasSetTextAction() and hasText(label))

    protected fun typed(label: String): String =
        field(label).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    protected fun type(
        label: String,
        text: String,
    ) {
        field(label).performScrollTo().performTextClearance()
        field(label).performTextInput(text)
    }

    /** What TalkBack reads, by how it starts: an ingredient, a total or a button. */
    protected fun said(start: String) = compose.onNodeWithContentDescription(start, substring = true)

    protected fun tapSaid(label: String) {
        compose.onNodeWithContentDescription(label).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** The row of an ingredient, which TalkBack starts with the name of its food. */
    protected fun line(name: String) = compose.onNodeWithContentDescription("$name, ", substring = true)

    protected fun talkBackRemoves(name: String) {
        val actions = line(name).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.single { it.label == "Retirer" }.action() }
        compose.waitForIdle()
    }

    /** The totals as TalkBack reads them, from the energy to the fibre. */
    protected fun assertTotals(vararg sentences: String) =
        sentences.forEach { compose.onNodeWithContentDescription(it).assertExists() }
}
