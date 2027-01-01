package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.component.SurfaceCard
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** The meals of [list], on one card. */
@Composable
internal fun MealsList(
    list: MealList.Loaded,
    onArchive: (MealRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A new search starts at the top, while a recreation keeps the place.
    val listState = rememberSaveable(list.query, saver = LazyListState.Saver) { LazyListState() }
    SideEffect {
        // A lazy list holds on to its first row: a meal restored above it would be out of sight.
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            listState.requestScrollToItem(0)
        }
    }
    SurfaceCard(
        modifier
            .padding(horizontal = LowCalcTheme.spacing.md)
            .padding(top = LowCalcTheme.spacing.sm, bottom = LowCalcTheme.spacing.md),
    ) {
        LazyColumn(state = listState) {
            itemsIndexed(list.rows, key = { _, meal -> meal.id }) { index, meal ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = LowCalcTheme.sizes.hairline,
                        color = LowCalcTheme.colors.hairline,
                    )
                }
                MealListRow(meal, onArchive = { onArchive(meal) })
            }
        }
    }
}
