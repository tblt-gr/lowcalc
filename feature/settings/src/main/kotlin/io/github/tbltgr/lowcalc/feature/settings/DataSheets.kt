package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.ConfirmSheet
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import java.time.ZoneId

/** Says, before the file picker, that the file is not encrypted. */
@Composable
internal fun ExportSheet(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmSheet(
        title = stringResource(R.string.settings_export),
        message = stringResource(R.string.settings_export_warning),
        confirmLabel = stringResource(R.string.settings_export_confirm),
        dismissLabel = stringResource(R.string.settings_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        // Nothing is lost.
        destructive = false,
    )
}

/** Says what the picked file holds, before it replaces the data. */
@Composable
internal fun RestoreSheet(
    summary: BackupSummary,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmSheet(
        title = stringResource(R.string.settings_restore_title),
        message =
            stringResource(
                R.string.settings_restore_message,
                backupDate(summary.createdAt, ZoneId.systemDefault(), stringResource(R.string.settings_first_day)),
                pluralStringResource(R.plurals.settings_foods, summary.foodCount, figure(summary.foodCount)),
                pluralStringResource(R.plurals.settings_meals, summary.mealCount, figure(summary.mealCount)),
            ),
        confirmLabel = stringResource(R.string.settings_restore_confirm),
        dismissLabel = stringResource(R.string.settings_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

private fun figure(count: Int): String = formatFigure(count.toDouble())
