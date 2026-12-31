package io.github.tbltgr.lowcalc

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.unit.Velocity

/**
 * The stretch of the system while it springs back from an edge: a scroller then takes a new touch at
 * once. The one of Android never stretches in these tests, which have no drawing to drive it.
 */
internal data object SpringingBack : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect =
        object : OverscrollEffect {
            override val isInProgress = true
            override val node: DelegatableNode = object : Modifier.Node() {}

            override fun applyToScroll(
                delta: Offset,
                source: NestedScrollSource,
                performScroll: (Offset) -> Offset,
            ) = performScroll(delta)

            override suspend fun applyToFling(
                velocity: Velocity,
                performFling: suspend (Velocity) -> Velocity,
            ) {
                val consumed = performFling(velocity)
                check(consumed.x.isFinite())
            }
        }
}
