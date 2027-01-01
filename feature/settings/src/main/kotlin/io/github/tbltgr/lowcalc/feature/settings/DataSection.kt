package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.SectionLabel
import io.github.tbltgr.lowcalc.core.designsystem.component.SurfaceCard
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

private enum class Entry { EXPORT, RESTORE, IMPORT }

/** The rows of the data. Under each of the first three, how what it started has ended. */
@Composable
internal fun DataSection(
    state: DataState,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onImport: () -> Unit,
    onOpenArchives: () -> Unit,
    modifier: Modifier = Modifier,
    onSeeOutcome: () -> Unit = {},
) {
    val running =
        when (state.step) {
            DataStep.Exporting -> Entry.EXPORT

            is DataStep.Reading, DataStep.Restoring -> Entry.RESTORE

            DataStep.Importing -> Entry.IMPORT

            // A confirmation is a sheet above the rows.
            DataStep.Idle, is DataStep.Confirming, DataStep.RestoringArchived -> null
        }
    val free = running == null && state.step != DataStep.RestoringArchived
    Column(modifier) {
        SectionLabel(text = stringResource(R.string.settings_data))
        SurfaceCard {
            DataRow(
                title = stringResource(R.string.settings_export),
                description = stringResource(R.string.settings_export_description),
                onClick = onExport,
                enabled = free,
                running = running == Entry.EXPORT,
            )
            OutcomeLine(state, Entry.EXPORT, onSeeOutcome)
            Separator()
            DataRow(
                title = stringResource(R.string.settings_restore),
                description = stringResource(R.string.settings_restore_description),
                onClick = onRestore,
                enabled = free,
                running = running == Entry.RESTORE,
            )
            OutcomeLine(state, Entry.RESTORE, onSeeOutcome)
            Separator()
            DataRow(
                title = stringResource(R.string.settings_import),
                description = stringResource(R.string.settings_import_description),
                onClick = onImport,
                enabled = free,
                running = running == Entry.IMPORT,
            )
            OutcomeLine(state, Entry.IMPORT, onSeeOutcome)
            Separator()
            DataRow(
                title = stringResource(R.string.settings_archives),
                description = stringResource(R.string.settings_archives_description),
                onClick = onOpenArchives,
                enabled = free,
                running = false,
            )
        }
    }
}

@Composable
private fun Separator(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, LowCalcTheme.sizes.hairline, LowCalcTheme.colors.hairline)
}

@Composable
private fun DataRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LowCalcTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = LowCalcTheme.sizes.rowMinHeight)
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs)) {
            Text(
                text = title,
                color = if (enabled) colors.textPrimary else colors.textSecondary,
                style = LowCalcTheme.typography.body,
            )
            Text(
                text =
                    when {
                        running -> stringResource(R.string.settings_busy)
                        !enabled -> stringResource(R.string.settings_wait)
                        else -> description
                    },
                color = colors.textSecondary,
                style = LowCalcTheme.typography.label,
            )
        }
        if (running) {
            CircularProgressIndicator(
                modifier = Modifier.size(LowCalcTheme.sizes.icon),
                color = colors.accent,
                strokeWidth = LowCalcTheme.sizes.indicator,
            )
        }
    }
}

@Composable
private fun OutcomeLine(
    state: DataState,
    entry: Entry,
    onSee: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outcome = state.outcome?.takeIf { it.entry == entry } ?: return
    // A screen reader announces the message when it appears: each outcome makes a new one.
    key(state.outcomes) {
        val inView = remember { BringIntoViewRequester() }
        // Already read before a rotation, it does not move the screen again.
        val new = remember { !state.seen }
        Text(
            text = outcome.text(state.imported),
            modifier =
                modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(inView)
                    .padding(horizontal = LowCalcTheme.spacing.md)
                    .padding(bottom = LowCalcTheme.spacing.sm)
                    // After the paddings: it is the text that has to show.
                    .onGloballyPositioned { if (it.isWhollyInView()) onSee() }
                    .semantics { liveRegion = LiveRegionMode.Polite },
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.bodyRegular,
        )
        // At large text the row that was tapped can be at the bottom of the screen.
        LaunchedEffect(Unit) { if (new) inView.bringIntoView() }
    }
}

/**
 * Whether all of it is in the window, or as much as what scrolls it can show at once: a glimpse of its edge,
 * or of a tab that a swipe only uncovers in part, is not reading it.
 */
private fun LayoutCoordinates.isWhollyInView(): Boolean {
    val shown = boundsInWindow()
    // What scrolls is the only thing around a line that can be shorter than it.
    val room = generateSequence(parentCoordinates) { it.parentCoordinates }.minOf { it.size.height }
    // A pixel of slack: the bounds are not whole numbers while something moves.
    return !shown.isEmpty && shown.width > size.width - 1 && shown.height > minOf(size.height, room) - 1
}

private val DataOutcome.entry: Entry
    get() =
        when (this) {
            DataOutcome.EXPORTED, DataOutcome.EXPORT_FAILED, DataOutcome.EXPORT_LEFT_A_FILE,
            DataOutcome.EXPORT_CONTENT_UNCERTAIN,
            -> Entry.EXPORT

            DataOutcome.EXPORT_LOST_EARLIER, DataOutcome.EXPORT_LOST_EARLIER_AND_LEFT_A_FILE -> Entry.EXPORT

            DataOutcome.EXPORT_MAY_HAVE_LOST, DataOutcome.EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE -> Entry.EXPORT

            DataOutcome.TOO_RECENT, DataOutcome.UNREADABLE -> Entry.RESTORE

            DataOutcome.RESTORED, DataOutcome.RESTORE_FAILED -> Entry.RESTORE

            DataOutcome.IMPORTED, DataOutcome.IMPORT_FAILED -> Entry.IMPORT
        }

/** [imported] is the number of foods of an import, which its sentence counts: a plural, unlike the others. */
@Composable
private fun DataOutcome.text(imported: Int): String =
    if (this == DataOutcome.IMPORTED) {
        pluralStringResource(R.plurals.settings_imported, imported, formatFigure(imported.toDouble()))
    } else {
        stringResource(message)
    }

private val DataOutcome.message: Int
    get() =
        when (this) {
            DataOutcome.EXPORTED -> R.string.settings_exported
            DataOutcome.EXPORT_FAILED -> R.string.settings_export_failed
            DataOutcome.EXPORT_CONTENT_UNCERTAIN -> R.string.settings_export_content_uncertain
            DataOutcome.EXPORT_LEFT_A_FILE -> R.string.settings_export_left_a_file
            DataOutcome.EXPORT_LOST_EARLIER -> R.string.settings_export_lost
            DataOutcome.EXPORT_LOST_EARLIER_AND_LEFT_A_FILE -> R.string.settings_export_lost_left_a_file
            DataOutcome.EXPORT_MAY_HAVE_LOST -> R.string.settings_export_may_have_lost
            DataOutcome.EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE -> R.string.settings_export_may_have_lost_left_a_file
            DataOutcome.TOO_RECENT -> R.string.settings_too_recent
            DataOutcome.UNREADABLE -> R.string.settings_unreadable
            DataOutcome.RESTORED -> R.string.settings_restored
            DataOutcome.RESTORE_FAILED -> R.string.settings_restore_failed
            DataOutcome.IMPORTED, DataOutcome.IMPORT_FAILED -> R.string.settings_import_failed
        }
