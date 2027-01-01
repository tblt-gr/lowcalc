package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.CrossButton
import io.github.tbltgr.lowcalc.core.designsystem.component.ListCard
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.SearchField
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food

/** The foods that are not archived, to choose the one to add to the meal. */
@Composable
internal fun FoodPicker(
    state: PickerState,
    onSearch: (String) -> Unit,
    onPick: (Food) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.picker_title)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(LowCalcTheme.colors.background)
                // The keyboard too: the list ends above it.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .semantics { paneTitle = title },
    ) {
        ScreenHeader(title = title) {
            CrossButton(stringResource(R.string.composer_close), onClick = onClose)
        }
        SearchField(
            query = state.query,
            onQueryChange = onSearch,
            placeholder = stringResource(R.string.picker_search),
            clearLabel = stringResource(R.string.picker_search_clear),
            modifier = Modifier.padding(horizontal = LowCalcTheme.spacing.md),
        )
        PickerContent(state.list, onPick)
    }
}

/** Nothing while loading. */
@Composable
private fun PickerContent(
    list: PickerList,
    onPick: (Food) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollable = modifier.verticalScroll(rememberScrollState())
    when (list) {
        PickerList.Loading -> {}

        PickerList.Unreadable -> {
            Notice(stringResource(R.string.picker_unreadable), scrollable)
        }

        is PickerList.Read -> {
            if (list.foods.isEmpty()) {
                Notice(stringResource(R.string.picker_empty), scrollable)
            } else {
                PickerFoods(list, onPick, modifier)
            }
        }
    }
}

@Composable
private fun PickerFoods(
    list: PickerList.Read,
    onPick: (Food) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = LowCalcTheme.spacing.md)) {
        Text(
            text = stringResource(R.string.picker_values_caption),
            modifier = Modifier.padding(top = LowCalcTheme.spacing.sm, bottom = LowCalcTheme.spacing.xs),
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.caption,
        )
        ListCard(
            items = list.foods,
            key = { it.id },
            scrollKey = list.query,
            modifier = Modifier.weight(1f, fill = false).padding(bottom = LowCalcTheme.spacing.md),
        ) { food ->
            PickerRow(food, onClick = { onPick(food) })
        }
    }
}
