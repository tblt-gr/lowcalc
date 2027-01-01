package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor

/**
 * The content of a scroll whose fields are not its direct children, as lines that each hold one. The field that
 * has the focus then stays in view whatever grows above it, at any depth.
 */
@Composable
fun NestedFields(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier then ContentElement, content = content)
}

/**
 * Calls [onMove] with where the bottom of what it is set on is within its parent, or within the content of the
 * nearest [NestedFields]: a scroll changes neither, and what appears or goes above it does.
 */
internal fun Modifier.onMovedInContent(onMove: (Float) -> Unit): Modifier = this then PlaceElement(onMove)

private object ContentKey

private class ContentNode :
    Modifier.Node(),
    LayoutAwareModifierNode,
    TraversableNode {
    override val traverseKey: Any = ContentKey
    var coordinates: LayoutCoordinates? = null

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }
}

private data object ContentElement : ModifierNodeElement<ContentNode>() {
    override fun create() = ContentNode()

    override fun update(node: ContentNode) = Unit
}

private class PlaceNode(
    var onMove: (Float) -> Unit,
) : Modifier.Node(),
    GlobalPositionAwareModifierNode {
    // Called too when an ancestor moves, which does not place this again.
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val content = (findNearestAncestor(ContentKey) as? ContentNode)?.coordinates?.takeIf { it.isAttached }
        val top = content?.localPositionOf(coordinates)?.y ?: coordinates.positionInParent().y
        onMove(top + coordinates.size.height)
    }
}

private data class PlaceElement(
    private val onMove: (Float) -> Unit,
) : ModifierNodeElement<PlaceNode>() {
    override fun create() = PlaceNode(onMove)

    override fun update(node: PlaceNode) {
        node.onMove = onMove
    }
}
