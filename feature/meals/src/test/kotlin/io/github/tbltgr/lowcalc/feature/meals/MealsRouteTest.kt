package io.github.tbltgr.lowcalc.feature.meals

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal const val PORRIDGE =
    "Porridge, 100 kilocalories, 10 grammes de protéines, 20 grammes de glucides, 5 grammes de lipides"
internal const val SEARCH = "Chercher un repas"
internal const val EMPTY = "Aucun repas"
internal const val FAILED = "L’opération n’a pas abouti. Réessaie."
internal const val SHEET_TITLE = "Archiver «\u00A0Porridge\u00A0»\u00A0?"
internal const val ARCHIVED = "«\u00A0Porridge\u00A0» archivé"

/** The route down to a repository in memory, driven as the user would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
internal abstract class MealsRouteTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected val repository = FakeSavedMealRepository(meal(1, "Porridge"), meal(2, "Salade"))

    /** What the list asked of the app. */
    protected val calls = mutableListOf<String>()

    protected fun show(meals: FakeSavedMealRepository = repository) {
        val viewModel = MealsViewModel(meals, SavedStateHandle())
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                MealsRoute(viewModel = viewModel, onAdd = { calls += "add" }, onOpen = { calls += "open $it" })
            }
        }
    }

    protected fun row(name: String) = compose.onNodeWithContentDescription("$name,", substring = true)

    protected fun askToArchive(name: String) {
        archiveFromTalkBack(name)
        compose.waitForIdle()
    }

    protected fun archiveFromTalkBack(name: String) {
        val actions = row(name).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.single { it.label == "Archiver" }.action() }
    }

    protected fun archive(name: String) {
        askToArchive(name)
        compose.onNodeWithText("Archiver").performClick()
        compose.waitForIdle()
    }

    protected val isAnnounced =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    protected fun many() = FakeSavedMealRepository(*Array(30) { meal(it + 1L, "Repas ${it + 10}") })
}
