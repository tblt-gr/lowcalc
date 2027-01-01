package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.component.AddButton
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.EmptyState
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.ListCard
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.SearchField
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoOffer
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food

@Composable
internal fun FoodsScreen(
    state: FoodsUiState,
    onQueryChange: (String) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Food) -> Unit,
    onAskToArchive: (Food) -> Unit,
    onConfirmArchive: () -> Unit,
    onDismissArchive: () -> Unit,
    onUndo: (UndoableItem) -> Unit,
    onForget: (UndoableItem) -> Unit,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title = stringResource(R.string.foods_title)) {
                AddButton(
                    contentDescription = stringResource(R.string.foods_add),
                    onClick = onAdd,
                    // At the margin of the content, not at that of a bare icon.
                    modifier = Modifier.padding(end = LowCalcTheme.spacing.md - LowCalcTheme.spacing.xs),
                )
            }
            SearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.foods_search),
                clearLabel = stringResource(R.string.foods_search_clear),
                // Room under the button of the header.
                modifier =
                    Modifier.padding(horizontal = LowCalcTheme.spacing.md).padding(top = LowCalcTheme.spacing.xs),
            )
            FailureLine(stringResource(R.string.foods_operation_failed), state.failures)
            FoodListContent(state.list, state.revealId, onReveal, onOpen, onAskToArchive)
        }
        UndoOffer(
            item = state.archived,
            message = state.archived?.let { stringResource(R.string.foods_archived, it.name) },
            undoLabel = stringResource(R.string.foods_cancel),
            onUndo = onUndo,
            onClose = onForget,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
    state.toArchive?.let { food ->
        ConfirmSheet(
            title = stringResource(R.string.foods_archive_title, food.name),
            message = stringResource(R.string.foods_archive_message),
            confirmLabel = stringResource(R.string.foods_archive),
            dismissLabel = stringResource(R.string.foods_cancel),
            onConfirm = onConfirmArchive,
            onDismiss = onDismissArchive,
        )
    }
}

/** Nothing while loading. */
@Composable
private fun FoodListContent(
    list: FoodList,
    revealId: Long?,
    onReveal: () -> Unit,
    onOpen: (Food) -> Unit,
    onAskToArchive: (Food) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollable = modifier.verticalScroll(rememberScrollState())
    when (list) {
        FoodList.Loading -> {}

        FoodList.Unreadable -> {
            Notice(stringResource(R.string.foods_unreadable), scrollable)
        }

        is FoodList.Read -> {
            when {
                list.foods.isNotEmpty() -> {
                    Foods(list, revealId, onReveal, onOpen, onAskToArchive, modifier)
                }

                list.query.isBlank() -> {
                    EmptyState(
                        title = stringResource(R.string.foods_empty_title),
                        message = stringResource(R.string.foods_empty_message),
                        modifier = scrollable,
                    )
                }

                else -> {
                    Notice(stringResource(R.string.foods_no_result, list.query.trim()), scrollable)
                }
            }
        }
    }
}

@Composable
private fun Foods(
    list: FoodList.Read,
    revealId: Long?,
    onReveal: () -> Unit,
    onOpen: (Food) -> Unit,
    onAskToArchive: (Food) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = LowCalcTheme.spacing.md)) {
        Text(
            text = stringResource(R.string.foods_values_caption),
            modifier = Modifier.padding(top = LowCalcTheme.spacing.sm, bottom = LowCalcTheme.spacing.xs),
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.caption,
        )
        ListCard(
            items = list.foods,
            key = { it.id },
            scrollKey = list.query,
            modifier = Modifier.weight(1f, fill = false).padding(bottom = LowCalcTheme.spacing.md),
            revealKey = revealId,
            onReveal = onReveal,
        ) { food ->
            FoodRow(food = food, onEdit = { onOpen(food) }, onArchive = { onAskToArchive(food) })
        }
    }
}
