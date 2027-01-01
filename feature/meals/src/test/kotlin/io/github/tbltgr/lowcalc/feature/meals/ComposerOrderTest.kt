package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Test

// The order of a French nutrition label.
private val LABEL_ORDER =
    listOf("Énergie", "Lipides", "Glucides", "Sucre libre", "Fibres", "Protéines", "Sel")

/** The order of the nutrients wherever the composer shows them. */
internal class ComposerOrderTest : ComposerRouteTest() {
    private fun nutrientOf(said: List<String>?): String? =
        LABEL_ORDER.find { label -> said?.any { it.startsWith("$label\u00A0:") } == true }

    /** The nutrients as shown, from the top down, which is also how TalkBack goes through them. */
    private fun shown(): List<String> =
        compose
            .onAllNodes(
                SemanticsMatcher("a value") {
                    nutrientOf(it.config.getOrNull(SemanticsProperties.ContentDescription)) != null
                },
                // The row of an ingredient gathers what its values say.
                useUnmergedTree = true,
            ).fetchSemanticsNodes()
            .sortedBy { it.positionInRoot.y }
            .map { checkNotNull(nutrientOf(it.config[SemanticsProperties.ContentDescription])) }

    @Test
    fun theNutrientsFollowTheOrderOfALabelInTheTotalsAndInALine() {
        show(id = 1)
        assertEquals(LABEL_ORDER, shown())

        line("Œuf").performSemanticsAction(SemanticsActions.Expand)
        compose.waitForIdle()

        assertEquals(LABEL_ORDER + LABEL_ORDER, shown())
    }
}
