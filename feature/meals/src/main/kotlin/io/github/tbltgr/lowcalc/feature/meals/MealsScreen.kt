package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoHost
import io.github.tbltgr.lowcalc.core.designsystem.component.showUndo
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Composable
internal fun MealsScreen(
    state: MealsUiState,
    onSearch: (String) -> Unit,
    onArchive: (ArchivedMeal) -> Unit,
    onUndo: (ArchivedMeal) -> Unit,
    onUndoClose: (ArchivedMeal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val undoMessage = remember { SnackbarHostState() }
    var askedId by rememberSaveable { mutableStateOf<Long?>(null) }
    UndoEffect(undoMessage, state.archived, onUndo, onUndoClose)
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title = stringResource(R.string.meals_title))
            SearchField(
                query = state.query,
                onQueryChange = onSearch,
                placeholder = stringResource(R.string.meals_search),
                clearLabel = stringResource(R.string.meals_search_clear),
                modifier = Modifier.padding(horizontal = LowCalcTheme.spacing.md),
            )
            if (state.failures > 0) {
                // A screen reader announces the message when it appears: each failure makes a new one.
                key(state.failures) { OperationFailed() }
            }
            MealsContent(state.list, onArchive = { askedId = it.id })
        }
        UndoHost(undoMessage, Modifier.align(Alignment.BottomCenter))
    }

    val asked = (state.list as? MealList.Loaded)?.rows?.find { it.id == askedId }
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
                    onArchive(ArchivedMeal(asked.id, asked.name))
                }
            },
            onDismiss = { askedId = null },
        )
    }
}

/**
 * Shows the undo message of [archived]. A screen that leaves, for a recreation or another tab, keeps
 * the meal: the message is shown again when it comes back.
 */
@Composable
private fun UndoEffect(
    host: SnackbarHostState,
    archived: ArchivedMeal?,
    onUndo: (ArchivedMeal) -> Unit,
    onClose: (ArchivedMeal) -> Unit,
) {
    val message = archived?.let { stringResource(R.string.meals_archived, it.name) }
    val label = stringResource(R.string.meals_cancel)
    val undo by rememberUpdatedState(onUndo)
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(host, archived) {
        if (archived == null || message == null) return@LaunchedEffect
        if (host.showUndo(message, label)) undo(archived) else close(archived)
    }
}

@Composable
private fun MealsContent(
    list: MealList,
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
                    MealsList(list, onArchive, modifier)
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

@Composable
private fun OperationFailed(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.meals_operation_failed),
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
