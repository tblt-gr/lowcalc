package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.EmptyState
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.SearchField
import io.github.tbltgr.lowcalc.core.designsystem.component.SurfaceCard
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoHost
import io.github.tbltgr.lowcalc.core.designsystem.component.showUndo
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food

@Composable
internal fun FoodsScreen(
    state: FoodsUiState,
    onQueryChange: (String) -> Unit,
    onAskToArchive: (Food) -> Unit,
    onConfirmArchive: () -> Unit,
    onDismissArchive: () -> Unit,
    onUndo: (ArchivedFood) -> Unit,
    onForget: (ArchivedFood) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title = stringResource(R.string.foods_title))
            SearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.foods_search),
                clearLabel = stringResource(R.string.foods_search_clear),
                modifier = Modifier.padding(horizontal = LowCalcTheme.spacing.md),
            )
            if (state.failures > 0) {
                // A screen reader announces the message when it appears: each failure makes a new one.
                key(state.failures) { OperationFailed() }
            }
            FoodListContent(state.list, onAskToArchive)
        }
        ArchivedMessage(state.archived, onUndo, onForget, Modifier.align(Alignment.BottomCenter))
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
                    Foods(list, onAskToArchive, modifier)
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
        SurfaceCard(Modifier.weight(1f, fill = false).padding(bottom = LowCalcTheme.spacing.md)) {
            // The results of another search start at the top, not where one of their foods was.
            key(list.query) {
                LazyColumn(state = rememberLazyListState()) {
                    itemsIndexed(list.foods, key = { _, food -> food.id }) { index, food ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = LowCalcTheme.sizes.hairline,
                                color = LowCalcTheme.colors.hairline,
                            )
                        }
                        FoodRow(food = food, onArchive = { onAskToArchive(food) })
                    }
                }
            }
        }
    }
}

/** Shows the message of [archived] for as long as the screen does, and again when it comes back. */
@Composable
private fun ArchivedMessage(
    archived: ArchivedFood?,
    onUndo: (ArchivedFood) -> Unit,
    onForget: (ArchivedFood) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val undo by rememberUpdatedState(onUndo)
    val forget by rememberUpdatedState(onForget)
    if (archived != null) {
        val message = stringResource(R.string.foods_archived, archived.name)
        val undoLabel = stringResource(R.string.foods_cancel)
        LaunchedEffect(archived) {
            if (snackbar.showUndo(message, undoLabel)) undo(archived) else forget(archived)
        }
    }
    UndoHost(snackbar, modifier)
}

@Composable
private fun OperationFailed(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.foods_operation_failed),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = LowCalcTheme.spacing.md)
                .padding(top = LowCalcTheme.spacing.xs)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = LowCalcTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
        style = LowCalcTheme.typography.caption,
    )
}

/** A single sentence where the list would be. */
@Composable
private fun Notice(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xl),
        color = LowCalcTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
        style = LowCalcTheme.typography.body,
    )
}
