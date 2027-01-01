package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.background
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
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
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
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                // Covers the tabs while the screens fade into each other.
                .background(LowCalcTheme.colors.background)
                // The keyboard too: what follows stays above it.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .semantics { paneTitle = title },
    ) {
        ScreenHeader(title = title) { CloseButton(onClick = actions.onClose) }
        when (state.status) {
            FormStatus.LOADING -> {}

            FormStatus.GONE -> {
                Notice(stringResource(R.string.food_form_gone))
            }

            FormStatus.UNREADABLE -> {
                Notice(stringResource(R.string.food_form_unreadable))
            }

            FormStatus.READY -> {
                FoodFields(
                    state = state,
                    actions =
                        actions.copy(
                            onCopy = { name ->
                                focus.clearFocus()
                                actions.onCopy(name)
                                // A new food: read from its start.
                                scope.launch { scroll.scrollTo(0) }
                            },
                        ),
                    modifier =
                        Modifier
                            .weight(1f)
                            .verticalScroll(scroll)
                            .padding(horizontal = LowCalcTheme.spacing.md)
                            .padding(top = LowCalcTheme.spacing.xs, bottom = LowCalcTheme.spacing.md),
                )
                FormFooter(state = state, onSave = actions.onSave)
            }
        }
    }
    if (state.asksArchive) {
        ConfirmSheet(
            title = stringResource(R.string.foods_archive_title, state.storedName),
            message = stringResource(R.string.foods_archive_message),
            confirmLabel = stringResource(R.string.foods_archive),
            dismissLabel = stringResource(R.string.foods_cancel),
            onConfirm = actions.onConfirmArchive,
            onDismiss = actions.onDismissArchive,
        )
    }
}

/** Under the fields, always in sight: what failed, and the button that saves. */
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
