package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/**
 * A list on one card, its rows divided by hairlines and kept apart by [key]. A new [scrollKey], a
 * new search for instance, starts at the top.
 */
@Composable
fun <T> ListCard(
    items: List<T>,
    key: (T) -> Any,
    scrollKey: Any,
    modifier: Modifier = Modifier,
    revealKey: Any? = null,
    onReveal: () -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    SurfaceCard(modifier) {
        key(scrollKey) {
            LazyColumn(state = rememberLazyListState()) {
                itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = LowCalcTheme.sizes.hairline,
                            color = LowCalcTheme.colors.hairline,
                        )
                    }
                    row(item)
                }
            }
        }
    }
}
