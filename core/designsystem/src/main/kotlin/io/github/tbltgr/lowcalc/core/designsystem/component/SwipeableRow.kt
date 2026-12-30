package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** What a swipe of a row does, shown behind it while it is dragged. */
data class RowAction(
    val label: String,
    @DrawableRes val icon: Int,
    val destructive: Boolean = false,
    val onAction: () -> Unit,
)

/**
 * A row of a list, swiped right for [startAction] and left for [endAction]. The action fires when
 * the row is released past its threshold. Every horizontal drag that starts on the row stays in it,
 * so that a pager around it never changes page, and each action is also a TalkBack action.
 */
@Composable
fun SwipeableRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    startAction: RowAction? = null,
    endAction: RowAction? = null,
    content: @Composable () -> Unit,
) {
    // Read through these by the gesture, which outlives the recompositions.
    val start by rememberUpdatedState(startAction)
    val end by rememberUpdatedState(endAction)
    val motion = LowCalcTheme.motion
    val animation by rememberUpdatedState(
        if (motion.shortMillis == 0) null else tween<Float>(motion.shortMillis, easing = motion.easing),
    )
    val swipe = remember { SwipeState() }
    val scope = rememberCoroutineScope()

    fun offset(width: Float) = swipe.offset(width, start != null, end != null)

    val gesture =
        Modifier.pointerInput(swipe) {
            val width = { size.width.toFloat() }
            detectHorizontalDragGestures(
                onDragStart = { swipe.grab(offset(width())) },
                onDragEnd = {
                    val released = offset(width())
                    val action = swipe.reached(released, start, end)
                    swipe.settle(scope, released, animation)
                    action?.onAction?.invoke()
                },
                // Taken over, by the back gesture of the system for instance: not a release.
                onDragCancel = { swipe.settle(scope, offset(width()), animation) },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    swipe.drag(amount)
                },
            )
        }
    SwipeLayout(
        swipe = swipe,
        startAction = startAction,
        endAction = endAction,
        modifier = modifier.then(gesture),
    ) {
        val actions =
            listOfNotNull(startAction, endAction).map { action ->
                CustomAccessibilityAction(action.label) {
                    action.onAction()
                    true
                }
            }
        Box(
            modifier =
                Modifier
                    .background(LowCalcTheme.colors.surface)
                    .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
                    .semantics(mergeDescendants = true) { customActions = actions },
            contentAlignment = Alignment.CenterStart,
            propagateMinConstraints = false,
        ) {
            content()
        }
    }
}

/** The content over the two actions, as tall as the tallest of the three. */
@Composable
private fun SwipeLayout(
    swipe: SwipeState,
    startAction: RowAction?,
    endAction: RowAction?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val startColor = actionColor(startAction)
    val endColor = actionColor(endAction)
    val minHeight = LowCalcTheme.sizes.rowMinHeight
    val minThreshold = LowCalcTheme.sizes.swipeThreshold

    fun offset(width: Float) = swipe.offset(width, startAction != null, endAction != null)

    Layout(
        contents =
            listOf(
                { if (startAction != null) ActionPanel(startAction) },
                { if (endAction != null) ActionPanel(endAction) },
                content,
            ),
        modifier =
            modifier.drawBehind {
                // Only what the row has uncovered.
                val offset = offset(size.width)
                if (offset > 0f) drawRect(startColor, size = Size(offset, size.height))
                if (offset < 0f) {
                    drawRect(endColor, topLeft = Offset(size.width + offset, 0f), size = Size(-offset, size.height))
                }
            },
    ) { (starts, ends, contents), constraints ->
        val width = constraints.maxWidth
        val panel = Constraints(maxWidth = width / 2)
        val startPanel = starts.firstOrNull()?.measure(panel)
        val endPanel = ends.firstOrNull()?.measure(panel)
        // Far enough for the whole label to show.
        swipe.startThreshold = maxOf(minThreshold.toPx(), startPanel?.width?.toFloat() ?: 0f)
        swipe.endThreshold = maxOf(minThreshold.toPx(), endPanel?.width?.toFloat() ?: 0f)
        val atLeast = maxOf(minHeight.roundToPx(), startPanel?.height ?: 0, endPanel?.height ?: 0)
        val body = contents.single().measure(Constraints(width, width, atLeast, Constraints.Infinity))
        val height = body.height
        layout(width, height) {
            // Physical sides, whatever the layout direction, as the gestures are.
            startPanel?.placeWithLayer(0, (height - startPanel.height) / 2) {
                alpha = if (offset(width.toFloat()) > 0f) 1f else 0f
            }
            endPanel?.placeWithLayer(width - endPanel.width, (height - endPanel.height) / 2) {
                alpha = if (offset(width.toFloat()) < 0f) 1f else 0f
            }
            body.placeWithLayer(0, 0) { translationX = offset(width.toFloat()) }
        }
    }
}
