package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NARROW = "fr-rFR-w320dp-h800dp-notlong-notround-port-notnight-xhdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class IconChoiceTest {
    @get:Rule
    val compose = createComposeRule()

    private var labels = listOf("Appareil", "Clair", "Sombre")
    private val calls = mutableListOf<String>()

    @Test
    fun tappingAnOptionCallsOnSelectOnce() {
        show()

        compose.onNodeWithText("Clair").performClick()

        assertEquals(listOf("Clair"), calls)
    }

    @Test
    fun eachTapIsReportedEvenOnTheChosenOption() {
        show(selected = "Clair")

        compose.onNodeWithText("Clair").performClick()
        compose.onNodeWithText("Sombre").performClick()

        assertEquals(listOf("Clair", "Sombre"), calls)
    }

    @Test
    fun onlyTheChosenOptionIsSelected() {
        show(selected = "Clair")

        compose.onNodeWithText("Clair").assertIsSelected()
        compose.onNodeWithText("Appareil").assertIsNotSelected()
        compose.onNodeWithText("Sombre").assertIsNotSelected()
    }

    @Test
    fun noOptionIsSelectedWhenNoneIsChosen() {
        show(selected = null)

        labels.forEach { compose.onNodeWithText(it).assertIsNotSelected() }
        compose.onNodeWithText("Clair").performClick()
        assertEquals(listOf("Clair"), calls)
    }

    @Test
    fun eachOptionIsARadioButtonOfOneGroup() {
        show()

        labels.forEach { label ->
            val option = compose.onNodeWithText(label)
            option.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            val parent = checkNotNull(option.fetchSemanticsNode().parent)
            assertEquals(true, SemanticsProperties.SelectableGroup in parent.config)
        }
    }

    @Test
    fun theLabelIsTheOnlyThingAnnounced() {
        show()

        labels.forEach { label ->
            val config = compose.onNodeWithText(label).fetchSemanticsNode().config
            assertEquals(listOf(label), config[SemanticsProperties.Text].map { it.text })
            assertEquals(false, SemanticsProperties.ContentDescription in config)
        }
    }

    @Test
    fun optionsShareTheWholeWidthAndAreTallEnoughToTap() {
        show()

        val nodes = labels.map { compose.onNodeWithText(it) }
        nodes.forEach { it.assertHeightIsAtLeast(48.dp) }
        val bounds = nodes.map { it.fetchSemanticsNode().boundsInRoot }
        val group = checkNotNull(nodes.first().fetchSemanticsNode().parent).boundsInRoot
        assertEquals(group.left, bounds.first().left, 1f)
        assertEquals(group.right, bounds.last().right, 1f)
        bounds.zipWithNext().forEach { (left, right) -> assertEquals(left.right, right.left, 1f) }
        bounds.forEach { assertEquals(group.width / labels.size, it.width, 1f) }
    }

    @Test
    fun noLabelIsCutAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        assertLabelsOnOneLine()
        assertEquals("side by side", 1, labels.map { bounds(it).top }.distinct().size)
    }

    @Test
    fun labelsStartOnOneLineWhenOneOfThemWraps() {
        labels = listOf("Comme le téléphone", "Clair", "Sombre")
        show()

        val tops =
            labels.map {
                compose
                    .onNodeWithText(it, useUnmergedTree = true)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }

        assertEquals("$tops", 1, tops.distinct().size)
    }

    @Test
    @Config(qualifiers = NARROW)
    fun optionsStackWhenAWordDoesNotFitItsShare() {
        RuntimeEnvironment.setFontScale(2f)
        show(selected = "Clair")

        assertLabelsOnOneLine()
        val bounds = labels.map { bounds(it) }
        val group = checkNotNull(compose.onNodeWithText("Clair").fetchSemanticsNode().parent)
        assertEquals(true, SemanticsProperties.SelectableGroup in group.config)
        bounds.zipWithNext().forEach { (upper, lower) -> assertEquals(upper.bottom, lower.top, 1f) }
        bounds.forEach { assertEquals(group.boundsInRoot.width, it.width, 1f) }
        compose.onNodeWithText("Clair").assertIsSelected()
        compose.onNodeWithText("Sombre").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("Sombre"), calls)
    }

    private fun bounds(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot

    private fun assertLabelsOnOneLine() =
        labels.forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
            val layout = layouts.single()
            assertEquals("$label is wrapped", 1, layout.lineCount)
            // A label wider than its option breaks onto a second line. hasVisualOverflow cannot
            // serve here: the layout read back from semantics is wider than the centred text.
            assertEquals("$label is cut at the bottom", false, layout.didOverflowHeight)
            assertEquals("$label is shortened", false, layout.isLineEllipsized(0))
        }

    // As on the settings screen: in a card, between the margins of the screen.
    private fun show(selected: String? = "Appareil") {
        val icons = listOf(R.drawable.ic_monitor_smartphone, R.drawable.ic_sun, R.drawable.ic_moon)
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                SurfaceCard(Modifier.padding(horizontal = LowCalcTheme.spacing.md)) {
                    IconChoice(
                        options = labels.zip(icons) { label, icon -> IconOption(label, icon, label) },
                        selected = selected,
                        onSelect = { calls += it },
                    )
                }
            }
        }
    }
}
