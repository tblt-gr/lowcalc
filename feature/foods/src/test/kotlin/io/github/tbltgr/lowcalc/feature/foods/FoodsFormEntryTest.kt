package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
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
class FoodsFormEntryTest {
    @get:Rule
    val compose = createComposeRule()

    private val repository = FakeFoodRepository(food(7, "Riz"))
    private val viewModel by lazy { FoodsViewModel(repository, SavedStateHandle()) }
    private val calls = mutableListOf<String>()
    private var archived by mutableStateOf<ArchivedFood?>(null)

    private fun show() =
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FoodsRoute(
                    viewModel = viewModel,
                    onAdd = { calls += "add" },
                    onOpen = { calls += "open $it" },
                    archived = archived,
                    onArchivedReceive = {
                        calls += "received"
                        archived = null
                    },
                )
            }
        }

    @Test
    fun thePlusButtonAsksForANewFood() {
        show()

        compose
            .onNodeWithContentDescription("Ajouter un aliment")
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf("add"), calls)
    }

    @Test
    fun aTapOnAFoodOpensIt() {
        show()

        compose.row("Riz").performClick()

        assertEquals(listOf("open 7"), calls)
    }

    @Test
    fun aSwipeRightOnAFoodOpensIt() {
        show()

        compose.row("Riz").performTouchInput { swipeRight() }

        assertEquals(listOf("open 7"), calls)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun talkBackHasAnActionToEdit() {
        show()

        val actions = compose.row("Riz").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { check(actions.first { it.label == "Modifier" }.action()) }

        assertEquals(listOf("open 7"), calls)
    }

    @Test
    fun aFoodArchivedInItsFormIsOfferedBack() {
        repository.setArchived(7)
        show()
        compose.row("Riz").assertDoesNotExist()

        archived = ArchivedFood(7, "Riz")

        compose.onNodeWithText("«\u00A0Riz\u00A0» archivé").assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.row("Riz").assertIsDisplayed()
        assertEquals(listOf("received"), calls)
        assertEquals(listOf("restore 7"), repository.writes)
    }

    @Test
    fun thePlusButtonEndsAtTheMarginOfTheContentWithRoomUnderIt() {
        show()

        val screen = compose.onRoot().getBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Ajouter un aliment").getBoundsInRoot()
        val search = compose.onNode(hasSetTextAction()).getBoundsInRoot()

        assertEquals(screen.right - 16.dp, button.right)
        assertTrue("${search.top - button.bottom} under the button", search.top - button.bottom >= 8.dp)
    }
}
