package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** The tab of the foods, on the state of [viewModel]. */
internal fun foodsTab(viewModel: FoodsViewModel): @Composable () -> Unit =
    { LowCalcTheme(darkTheme = false) { FoodsRoute(viewModel = viewModel) } }

/** The row of the food [name], which TalkBack reads as one sentence that starts with it. */
internal fun ComposeTestRule.row(name: String) = onNodeWithContentDescription("$name, ", substring = true)

internal fun ComposeTestRule.search(query: String) = onNode(hasSetTextAction()).performTextInput(query)

/** Swipes the row left and confirms in the sheet. */
internal fun ComposeTestRule.archive(name: String) {
    row(name).performTouchInput { swipeLeft() }
    onNodeWithText("Archiver").performClick()
}
