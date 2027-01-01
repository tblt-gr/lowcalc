package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.EmptyState
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.ListCard
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

@Composable
internal fun ArchivesScreen(
    state: ArchivesUiState,
    onBack: () -> Unit,
    onRestore: (ArchivedItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A sub-screen: it hides the tabs and keeps clear of the system bars itself.
    Column(
        modifier
            .fillMaxSize()
            .background(LowCalcTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Header(onBack)
        FailureLine(stringResource(R.string.settings_archives_failed), state.failures)
        ArchivesContent(state.list, onRestore)
    }
}

// As the header of a tab, with the way back before the title.
@Composable
private fun Header(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LowCalcTheme.sizes.headerHeight)
                .padding(horizontal = LowCalcTheme.spacing.xxs)
                .padding(top = LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(LowCalcTheme.sizes.touchTarget)) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.settings_archives_back),
                tint = LowCalcTheme.colors.textPrimary,
            )
        }
        Text(
            text = stringResource(R.string.settings_archives),
            modifier = Modifier.weight(1f).padding(vertical = LowCalcTheme.spacing.xs).semantics { heading() },
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.title,
        )
    }
}

/** Nothing while loading. */
@Composable
private fun ArchivesContent(
    list: ArchiveList,
    onRestore: (ArchivedItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (list) {
        ArchiveList.Loading -> {}

        ArchiveList.Unreadable -> {
            Notice(
                stringResource(R.string.settings_archives_unreadable),
                modifier.verticalScroll(rememberScrollState()),
            )
        }

        is ArchiveList.Read -> {
            if (list.items.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.settings_archives_empty_title),
                    message = stringResource(R.string.settings_archives_empty_message),
                    modifier = modifier.verticalScroll(rememberScrollState()),
                )
            } else {
                Archives(list.items, onRestore, modifier)
            }
        }
    }
}

@Composable
private fun Archives(
    items: List<ArchivedItem>,
    onRestore: (ArchivedItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val foods = stringResource(R.string.settings_archives_foods)
    val meals = stringResource(R.string.settings_archives_meals)
    val firstOfEachKind = items.distinctBy { it.kind }
    ListCard(
        items = items,
        // Foods and meals are numbered apart: an id alone names two rows.
        key = { "${it.kind} ${it.id}" },
        scrollKey = Unit,
        modifier =
            modifier
                .padding(horizontal = LowCalcTheme.spacing.md)
                .padding(top = LowCalcTheme.spacing.sm, bottom = LowCalcTheme.spacing.md),
        heading = { item ->
            when {
                item !in firstOfEachKind -> null
                item.kind == ArchivedKind.FOOD -> foods
                else -> meals
            }
        },
    ) { item ->
        ArchiveRow(item, onRestore = { onRestore(item) })
    }
}

/** The button goes below a name that leaves it no room. */
@Composable
private fun ArchiveRow(
    item: ArchivedItem,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = stringResource(R.string.settings_archives_restore_item, item.name)
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LowCalcTheme.sizes.rowMinHeight)
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xxs),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.name,
            modifier = Modifier.padding(vertical = LowCalcTheme.spacing.xs),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.body,
        )
        // It takes what the name leaves: on its own line, the button stays at the end.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            TextButton(
                onClick = onRestore,
                modifier =
                    Modifier
                        .heightIn(min = LowCalcTheme.sizes.touchTarget)
                        .semantics { contentDescription = spoken },
                shape = LowCalcTheme.shapes.control,
            ) {
                Text(
                    text = stringResource(R.string.settings_archives_restore),
                    modifier = Modifier.clearAndSetSemantics {},
                    style = LowCalcTheme.typography.body,
                )
            }
        }
    }
}
