package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.EmptyState
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.ListCard
import io.github.tbltgr.lowcalc.core.designsystem.component.ListHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.SearchField
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoOffer
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Composable
internal fun MealsScreen(
    state: MealsUiState,
    onSearch: (String) -> Unit,
    onArchive: (Long, String) -> Unit,
    onUndo: (UndoableItem) -> Unit,
    onForget: (UndoableItem) -> Unit,
    onReveal: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var askedId by rememberSaveable { mutableStateOf<Long?>(null) }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ListHeader(
                title = stringResource(R.string.meals_title),
                addLabel = stringResource(R.string.meals_add),
                onAdd = onAdd,
            )
            SearchField(
                query = state.query,
                onQueryChange = onSearch,
                placeholder = stringResource(R.string.meals_search),
                clearLabel = stringResource(R.string.meals_search_clear),
                // Room under the button of the header.
                modifier =
                    Modifier.padding(horizontal = LowCalcTheme.spacing.md).padding(top = LowCalcTheme.spacing.xs),
            )
            FailureLine(stringResource(R.string.meals_operation_failed), state.failures)
            MealsContent(
                list = state.list,
                revealId = state.revealId,
                onReveal = onReveal,
                onOpen = { onOpen(it.id) },
                onArchive = { askedId = it.id },
            )
        }
        UndoOffer(
            item = state.archived,
            message = state.archived?.let { stringResource(R.string.meals_archived, it.name) },
            undoLabel = stringResource(R.string.meals_cancel),
            onUndo = onUndo,
            onClose = onForget,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    val asked = (state.list as? MealList.Loaded)?.rows?.find { it.id == askedId }
    // A meal that left the list is forgotten, or its sheet would come back with it. While the meals
    // load, as after the death of the process, nothing is known yet.
    if (asked == null && state.list != MealList.Loading) {
        SideEffect { askedId = null }
    }
    if (asked != null) {
        ConfirmSheet(
            title = stringResource(R.string.meals_archive_title, asked.name),
            message = stringResource(R.string.meals_archive_message),
            confirmLabel = stringResource(R.string.meals_archive),
            dismissLabel = stringResource(R.string.meals_cancel),
            onConfirm = {
                // The sheet has its own window: a second tap can come before it is gone.
                if (askedId == asked.id) {
                    askedId = null
                    onArchive(asked.id, asked.name)
                }
            },
            onDismiss = { askedId = null },
        )
    }
}

@Composable
private fun MealsContent(
    list: MealList,
    revealId: Long?,
    onReveal: () -> Unit,
    onOpen: (MealRow) -> Unit,
    onArchive: (MealRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (list) {
        // Nothing to say yet.
        MealList.Loading -> {}

        MealList.Unreadable -> {
            Notice(stringResource(R.string.meals_unreadable), modifier.verticalScroll(rememberScrollState()))
        }

        is MealList.Loaded -> {
            when {
                list.rows.isNotEmpty() -> {
                    ListCard(
                        items = list.rows,
                        key = { it.id },
                        scrollKey = list.query,
                        modifier =
                            modifier
                                .padding(horizontal = LowCalcTheme.spacing.md)
                                .padding(top = LowCalcTheme.spacing.sm, bottom = LowCalcTheme.spacing.md),
                        revealKey = revealId,
                        onReveal = onReveal,
                    ) { meal ->
                        MealListRow(meal, onEdit = { onOpen(meal) }, onArchive = { onArchive(meal) })
                    }
                }

                list.query.isBlank() -> {
                    EmptyState(
                        title = stringResource(R.string.meals_empty_title),
                        message = stringResource(R.string.meals_empty_message),
                        modifier = modifier.verticalScroll(rememberScrollState()),
                    )
                }

                else -> {
                    Notice(
                        stringResource(R.string.meals_no_result, list.query.trim()),
                        modifier.verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}
