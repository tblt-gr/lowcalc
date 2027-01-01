package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.CrossButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.launch

@Composable
internal fun FoodFormScreen(
    state: FoodFormState,
    actions: FoodFormActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(if (state.id == null) R.string.food_form_new else R.string.food_form_edit)
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                // Covers the tabs while the screens fade into each other.
                .background(LowCalcTheme.colors.background)
                // The keyboard too: what follows stays above it.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .semantics { paneTitle = title },
    ) {
        // Too short to hold the header and the button in place around a field: they scroll with it.
        val searching = state.scanStep is ScanStep.Searching
        // The code is looked for among the foods: the fields may be about to change.
        val reading = state.scanStep is ScanStep.Reading
        val scrolled =
            maxHeight < LowCalcTheme.sizes.shortScreen && state.status == FormStatus.READY && !searching && !reading
        val header = @Composable {
            ScreenHeader(title = title) {
                CrossButton(stringResource(R.string.food_form_close), onClick = actions.onClose)
            }
        }
        Column(Modifier.fillMaxSize()) {
            if (!scrolled) header()
            when (state.status) {
                FormStatus.LOADING -> {}

                FormStatus.GONE -> {
                    Notice(stringResource(R.string.food_form_gone))
                }

                FormStatus.UNREADABLE -> {
                    Notice(stringResource(R.string.food_form_unreadable))
                }

                FormStatus.READY if searching -> {
                    ScanSearch(actions.onCancelScan, Modifier.verticalScroll(rememberScrollState()))
                }

                FormStatus.READY if reading -> {}

                FormStatus.READY -> {
                    val scroll = rememberScrollState()
                    val scope = rememberCoroutineScope()
                    val focus = LocalFocusManager.current
                    Column(Modifier.weight(1f).verticalScroll(scroll)) {
                        if (scrolled) header()
                        FoodFields(
                            state = state,
                            actions =
                                actions.copy(
                                    onScan = {
                                        // The camera would open above a keyboard that is leaving.
                                        focus.clearFocus()
                                        actions.onScan()
                                    },
                                    onCopy = { name ->
                                        focus.clearFocus()
                                        actions.onCopy(name)
                                        // A new food: read from its start.
                                        scope.launch { scroll.scrollTo(0) }
                                    },
                                ),
                            modifier =
                                Modifier
                                    .padding(horizontal = LowCalcTheme.spacing.md)
                                    .padding(top = LowCalcTheme.spacing.xs, bottom = LowCalcTheme.spacing.md),
                        )
                        if (scrolled) FormFooter(state = state, onSave = actions.onSave)
                    }
                    if (!scrolled) FormFooter(state = state, onSave = actions.onSave)
                }
            }
        }
    }
    FormSheets(state, actions)
}

@Composable
private fun FormSheets(
    state: FoodFormState,
    actions: FoodFormActions,
) {
    val archived = (state.scanStep as? ScanStep.Archived)?.food
    // Taken away by the first tap on "Restaurer".
    if (archived != null && !state.busy) {
        ScanArchivedSheet(archived.name, actions.onRestoreScanned, actions.onCancelScan)
    }
    if (state.asksArchive) {
        val message = stringResource(R.string.foods_archive_message)
        val unsaved = stringResource(R.string.food_form_archive_unsaved)
        ConfirmSheet(
            title = stringResource(R.string.foods_archive_title, state.storedName),
            message = if (state.changed) "$message $unsaved" else message,
            confirmLabel = stringResource(R.string.foods_archive),
            dismissLabel = stringResource(R.string.foods_cancel),
            onConfirm = actions.onConfirmArchive,
            onDismiss = actions.onDismissArchive,
        )
    }
    if (state.asksLeave) LeaveSheet(actions.onAbandon, actions.onStay)
    // The same question before a scan ends on a known food.
    if (state.scanStep is ScanStep.Dropping && !state.busy) {
        LeaveSheet(actions.onDropForScanned, actions.onCancelScan)
    }
}

@Composable
private fun LeaveSheet(
    onAbandon: () -> Unit,
    onStay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmSheet(
        title = stringResource(R.string.food_form_leave_title),
        message = stringResource(R.string.food_form_leave_message),
        confirmLabel = stringResource(R.string.food_form_leave_confirm),
        dismissLabel = stringResource(R.string.food_form_leave_stay),
        onConfirm = onAbandon,
        onDismiss = onStay,
        modifier = modifier,
    )
}

/** What failed, and the button that saves. In sight under the fields, unless the screen is short. */
@Composable
private fun FormFooter(
    state: FoodFormState,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val message =
            when (state.failure) {
                FormFailure.SAVE -> R.string.food_form_save_failed
                FormFailure.OPERATION, null -> R.string.foods_operation_failed
            }
        FailureLine(stringResource(message), state.failures)
        FormButton(
            label = stringResource(R.string.food_form_save),
            onClick = onSave,
            modifier =
                Modifier.padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
            kind = FormButtonKind.MAIN,
            // Off from the tap until the screen has left.
            enabled = !state.busy && state.done == null,
        )
    }
}
