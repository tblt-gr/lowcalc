package io.github.tbltgr.lowcalc.feature.foods

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.SaidText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.delay

/** The button that scans, first of the form, and what the last scan has to say. */
@Composable
internal fun ScanSection(
    state: FoodFormState,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
    messageModifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs)) {
        FormButton(
            label = stringResource(R.string.scan_button),
            onClick = onScan,
            enabled = !state.busy && state.done == null,
        )
        state.scanMessage?.let { SaidText(stringResource(it.text), messageModifier) }
    }
}

/** In place of the fields while Open Food Facts is asked: nothing typed then could be lost to its answer. */
@Composable
internal fun ScanSearch(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Notice(stringResource(R.string.scan_searching))
        FormButton(
            label = stringResource(R.string.scan_cancel),
            onClick = onCancel,
            modifier = Modifier.padding(horizontal = LowCalcTheme.spacing.md),
        )
    }
}

/** Asks to restore the archived food that has the code read. */
@Composable
internal fun ScanArchivedSheet(
    name: String,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // It may follow another sheet, whose button was where this one is: the second tap of a double one on that
    // one restores nothing.
    var settled by remember { mutableStateOf(false) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(Unit) {
        delay(doubleTap)
        settled = true
    }
    ConfirmSheet(
        title = stringResource(R.string.scan_archived_title, name),
        message = stringResource(R.string.scan_archived_message),
        confirmLabel = stringResource(R.string.scan_restore),
        dismissLabel = stringResource(R.string.scan_cancel),
        onConfirm = { if (settled) onRestore() },
        onDismiss = onCancel,
        modifier = modifier,
        destructive = false,
    )
}

@get:StringRes
private val ScanMessage.text: Int
    get() =
        when (this) {
            ScanMessage.SHOP_LABEL -> R.string.scan_shop_label
            ScanMessage.NOT_FOUND -> R.string.scan_not_found
            ScanMessage.OFFLINE -> R.string.scan_offline
            ScanMessage.TIMED_OUT -> R.string.scan_timed_out
            ScanMessage.UNAVAILABLE -> R.string.scan_unavailable
            ScanMessage.INVALID_RESPONSE -> R.string.scan_invalid_response
            ScanMessage.CAMERA_REFUSED -> R.string.scan_camera_refused
            ScanMessage.NO_SCANNER -> R.string.scan_no_scanner
        }
