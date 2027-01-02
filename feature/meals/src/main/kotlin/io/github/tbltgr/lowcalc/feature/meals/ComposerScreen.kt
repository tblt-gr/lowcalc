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
import io.github.tbltgr.lowcalc.core.designsystem.component.NestedFields
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.rememberFormFocus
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
        // Too short to hold the header and the buttons in place around a field: they scroll with it. The
        // composer has a row of buttons more than the other forms.
        val least = LowCalcTheme.sizes.shortScreen + LowCalcTheme.sizes.touchTarget
        val scrolled = maxHeight < least && status == ComposerStatus.READY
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
                    val focus = rememberFormFocus(state.attention, actions.onAttend)
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        if (scrolled) header()
                        // A quantity is typed in a field deep in its line.
                        NestedFields {
                            ComposerFields(
                                state = state,
                                actions = actions,
                                focus = focus,
                                modifier =
                                    Modifier
                                        .padding(horizontal = LowCalcTheme.spacing.md)
                                        .padding(top = LowCalcTheme.spacing.xs, bottom = LowCalcTheme.spacing.md),
                            )
                        }
                        if (scrolled) ComposerFooter(state, actions, focus)
                    }
                    if (!scrolled) ComposerFooter(state, actions, focus)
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
