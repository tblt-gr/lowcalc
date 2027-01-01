package io.github.tbltgr.lowcalc.feature.meals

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.CrossButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.NestedFields
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Composable
internal fun ComposerScreen(
    state: ComposerState,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(if (state.id == null) R.string.composer_new else R.string.composer_edit)
    val status = state.shownStatus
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
        val scrolled = maxHeight < LowCalcTheme.sizes.shortScreen && status == ComposerStatus.READY
        val header = @Composable {
            ScreenHeader(title = title) {
                CrossButton(stringResource(R.string.composer_close), onClick = actions.onClose)
            }
        }
        Column(Modifier.fillMaxSize()) {
            if (!scrolled) header()
            when (status) {
                ComposerStatus.LOADING -> {}

                ComposerStatus.GONE -> {
                    Notice(stringResource(R.string.composer_gone))
                }

                ComposerStatus.UNREADABLE -> {
                    Notice(stringResource(R.string.composer_unreadable))
                }

                ComposerStatus.READY -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        if (scrolled) header()
                        // A quantity is typed in a field deep in its line.
                        NestedFields {
                            ComposerFields(
                                state = state,
                                actions = actions,
                                modifier =
                                    Modifier
                                        .padding(horizontal = LowCalcTheme.spacing.md)
                                        .padding(top = LowCalcTheme.spacing.xs, bottom = LowCalcTheme.spacing.md),
                            )
                        }
                        if (scrolled) ComposerFooter(state = state, onSave = actions.onSave)
                    }
                    if (!scrolled) ComposerFooter(state = state, onSave = actions.onSave)
                }
            }
        }
    }
    ComposerSheets(state, actions)
}

@Composable
private fun ComposerSheets(
    state: ComposerState,
    actions: ComposerActions,
) {
    if (state.asksArchive) {
        val message = stringResource(R.string.meals_archive_message)
        val unsaved = stringResource(R.string.composer_archive_unsaved)
        ConfirmSheet(
            title = stringResource(R.string.meals_archive_title, state.storedName),
            message = if (state.changed) "$message $unsaved" else message,
            confirmLabel = stringResource(R.string.meals_archive),
            dismissLabel = stringResource(R.string.meals_cancel),
            onConfirm = actions.onConfirmArchive,
            onDismiss = actions.onDismissArchive,
        )
    }
    if (state.asksLeave) {
        ConfirmSheet(
            title = stringResource(R.string.composer_leave_title),
            message = stringResource(R.string.composer_leave_message),
            confirmLabel = stringResource(R.string.composer_leave_confirm),
            dismissLabel = stringResource(R.string.composer_leave_stay),
            onConfirm = actions.onAbandon,
            onDismiss = actions.onStay,
        )
    }
}

/** What failed, and the button that saves. In sight under the fields, unless the screen is short. */
@Composable
private fun ComposerFooter(
    state: ComposerState,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val message =
            when (state.failure) {
                ComposerFailure.SAVE -> R.string.composer_save_failed
                ComposerFailure.OPERATION, null -> R.string.meals_operation_failed
            }
        FailureLine(stringResource(message), state.failures)
        FormButton(
            label = stringResource(R.string.composer_save),
            onClick = onSave,
            modifier =
                Modifier.padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
            kind = FormButtonKind.MAIN,
            // Off from the tap until the screen has left.
            enabled = !state.busy && state.done == null,
        )
    }
}
