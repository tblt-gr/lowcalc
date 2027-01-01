package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/**
 * A list on one card, its rows divided by hairlines and kept apart by [key]. A new [scrollKey], a
 * new search for instance, starts at the top. Once the row of [revealKey] is there, it is brought
 * into view if it is not, and [onReveal] is called; nothing else moves the list. [heading] names the
 * section that a row starts, above it on the card, and is null for any other row.
 */
@Composable
fun <T> ListCard(
    items: List<T>,
    key: (T) -> Any,
    scrollKey: Any,
    modifier: Modifier = Modifier,
    revealKey: Any? = null,
    onReveal: () -> Unit = {},
    heading: (T) -> String? = { null },
    row: @Composable (T) -> Unit,
) {
    SurfaceCard(modifier) {
        key(scrollKey) {
            val state = rememberLazyListState()
            if (revealKey != null) {
                val index = items.indexOfFirst { key(it) == revealKey }
                val reveal by rememberUpdatedState(onReveal)
                LaunchedEffect(revealKey, index) {
                    if (index < 0) return@LaunchedEffect
                    // Until the next frame, the list has not laid out the rows it now has.
                    withFrameNanos {}
                    try {
                        state.bringIntoView(index, revealKey)
                    } catch (_: CancellationException) {
                        // A finger holds the list, which stays where it is put. The request is answered
                        // all the same, or the list would move later. Unless the effect itself ends.
                        currentCoroutineContext().ensureActive()
                    }
                    reveal()
                }
            }
            LazyColumn(state = state) {
                itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = LowCalcTheme.sizes.hairline,
                            color = LowCalcTheme.colors.hairline,
                        )
                    }
                    heading(item)?.let {
                        SectionLabel(
                            text = it,
                            modifier =
                                Modifier
                                    .padding(horizontal = LowCalcTheme.spacing.md)
                                    .padding(top = LowCalcTheme.spacing.sm),
                        )
                    }
                    row(item)
                }
            }
        }
    }
}

/** Moves the list as little as it takes: to a row cut at the bottom, or else the row goes on top. */
private suspend fun LazyListState.bringIntoView(
    index: Int,
    key: Any,
) {
    val row = layoutInfo.visibleItemsInfo.find { it.key == key }
    val start = layoutInfo.viewportStartOffset
    if (row == null || row.offset < start) {
        scrollToItem(index)
        return
    }
    val cut = row.offset + row.size - layoutInfo.viewportEndOffset
    // A row taller than the list shows its top.
    if (cut > 0) scrollBy(minOf(cut, row.offset - start).toFloat())
}
