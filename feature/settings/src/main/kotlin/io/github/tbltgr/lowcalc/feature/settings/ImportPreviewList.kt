package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.ListCard
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.importing.CsvRow

/** The kinds of lines, in the order of their lists: what asks for a look comes before the long one. */
private enum class Section(
    val title: Int,
) {
    REJECTED(R.string.import_rejected),
    DUPLICATES(R.string.import_duplicates),
    INCONSISTENT(R.string.import_inconsistent),
    INCOMPLETE(R.string.import_incomplete),
    NEW(R.string.import_new),
}

// The counts, in the order the user knows them.
private val Counted =
    listOf(Section.NEW, Section.DUPLICATES, Section.INCONSISTENT, Section.INCOMPLETE, Section.REJECTED)

private sealed interface PreviewItem {
    val key: String

    data class Count(
        val section: Section,
        val count: Int,
    ) : PreviewItem {
        override val key = "count:${section.name}"
    }

    data object IncludeDuplicates : PreviewItem {
        override val key = "include"
    }

    /** A line can be in several sections: it is told apart by both. */
    data class Line(
        val section: Section,
        val row: CsvRow,
        val first: Boolean,
    ) : PreviewItem {
        override val key = "${section.name}:${row.line}"
    }

    /** On a short screen, what is otherwise below the list: after the counts, not after thousands of lines. */
    data object Actions : PreviewItem {
        override val key = "actions"
    }
}

private fun ImportPreview.rows(section: Section): List<CsvRow> =
    when (section) {
        Section.REJECTED -> plan.rejected
        Section.DUPLICATES -> plan.duplicates
        Section.INCONSISTENT -> inconsistent
        Section.INCOMPLETE -> incomplete
        Section.NEW -> plan.newRows
    }

private fun items(
    preview: ImportPreview,
    scrolled: Boolean,
): List<PreviewItem> =
    buildList {
        for (section in Counted) {
            add(PreviewItem.Count(section, preview.rows(section).size))
            if (section == Section.DUPLICATES && preview.plan.duplicates.isNotEmpty()) {
                add(PreviewItem.IncludeDuplicates)
            }
        }
        if (scrolled) add(PreviewItem.Actions)
        for (section in Section.entries) {
            preview.rows(section).forEachIndexed { index, row -> add(PreviewItem.Line(section, row, index == 0)) }
        }
    }

/** The counts and the lines of the preview, on one card, and the buttons that answer it. */
@Composable
internal fun ImportPreviewList(
    state: ImportUiState,
    preview: ImportPreview,
    scrolled: Boolean,
    onClose: () -> Unit,
    onIncludeDuplicates: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = remember(preview, scrolled) { items(preview, scrolled) }
    val titles = Section.entries.associateWith { stringResource(it.title) }
    val found = preview.plan.newRows.size
    val ready = pluralStringResource(R.plurals.import_ready, found, formatFigure(found.toDouble()))
    val actions = @Composable {
        Actions(preview.imported.size, !state.busy, onConfirm, onClose)
    }
    Column(modifier.fillMaxSize()) {
        FailureLine(stringResource(R.string.import_changed), state.changes)
        // A screen reader says the title of a pane as it appears: once, whatever the list then composes again.
        Box(Modifier.weight(1f).semantics { paneTitle = ready }) {
            ListCard(
                items = items,
                key = { it.key },
                scrollKey = Unit,
                modifier =
                    Modifier
                        .padding(horizontal = LowCalcTheme.spacing.md)
                        .padding(vertical = LowCalcTheme.spacing.xs),
                heading = { item -> (item as? PreviewItem.Line)?.takeIf { it.first }?.let { titles[it.section] } },
            ) { item ->
                when (item) {
                    is PreviewItem.Count -> CountRow(titles.getValue(item.section), item.count)
                    PreviewItem.IncludeDuplicates -> IncludeRow(preview.includeDuplicates, onIncludeDuplicates)
                    is PreviewItem.Line -> LineRow(item.row)
                    PreviewItem.Actions -> actions()
                }
            }
        }
        if (!scrolled) actions()
    }
}

@Composable
private fun CountRow(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.body,
        )
        Text(
            text = formatFigure(count.toDouble()),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.body,
        )
    }
}

@Composable
private fun IncludeRow(
    include: Boolean,
    onInclude: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .toggleable(value = include, role = Role.Switch, onValueChange = onInclude)
                .heightIn(min = LowCalcTheme.sizes.touchTarget)
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.import_include_duplicates),
            modifier = Modifier.weight(1f),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.bodyRegular,
        )
        // The row takes the touch.
        Switch(checked = include, onCheckedChange = null)
    }
}

@Composable
private fun LineRow(
    row: CsvRow,
    modifier: Modifier = Modifier,
) {
    Text(
        text = lineText(row),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
        color = LowCalcTheme.colors.textPrimary,
        style = LowCalcTheme.typography.bodyRegular,
    )
}

@Composable
private fun Actions(
    count: Int,
    free: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
    ) {
        FormButton(
            label = pluralStringResource(R.plurals.import_confirm, count, formatFigure(count.toDouble())),
            onClick = onConfirm,
            kind = FormButtonKind.MAIN,
            enabled = free && count > 0,
        )
        FormButton(label = stringResource(R.string.settings_cancel), onClick = onCancel)
    }
}
