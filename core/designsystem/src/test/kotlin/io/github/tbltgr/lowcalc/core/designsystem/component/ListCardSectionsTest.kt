package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Two sections of twenty rows: the second starts below what the list shows.
private val Items = List(40) { it }

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ListCardSectionsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ListCard(
                    items = Items,
                    key = { it },
                    scrollKey = Unit,
                    modifier = Modifier.height(400.dp),
                    heading = {
                        when (it) {
                            0 -> "Premiers"
                            20 -> "Suivants"
                            else -> null
                        }
                    },
                ) { item ->
                    Text("Ligne $item", Modifier.fillMaxWidth().height(60.dp))
                }
            }
        }
    }

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun aSectionIsNamedOnceAboveItsFirstRowAndReadAsAHeading() {
        show()

        compose.onNode(hasText("Premiers") and isHeading).assertIsDisplayed()
        assertTrue(top("Premiers") < top("Ligne 0"))
        compose.onAllNodesWithText("Premiers").assertCountEquals(1)
    }

    @Test
    fun theSectionsAreOneListThatScrolls() {
        show()

        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Suivants"))

        compose.onNode(hasText("Suivants") and isHeading).assertIsDisplayed()
        assertTrue(top("Suivants") < top("Ligne 20"))
    }
}
