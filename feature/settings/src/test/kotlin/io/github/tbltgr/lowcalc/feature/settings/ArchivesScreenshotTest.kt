package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollToNode
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun food(
    id: Long,
    name: String,
) = ArchivedItem(ArchivedKind.FOOD, id, name)

private fun meal(
    id: Long,
    name: String,
) = ArchivedItem(ArchivedKind.MEAL, id, name)

private val Items =
    listOf(
        food(1, "Compote de pommes et de poires sans sucres ajoutés de la maison"),
        food(2, "Flocons d’avoine"),
        food(3, "Lait demi-écrémé"),
        food(4, "Œuf"),
        meal(1, "Porridge"),
        meal(2, "Salade composée du dimanche midi avec sa vinaigrette"),
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ArchivesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = screen("archives_light", dark = false)

    @Test
    fun dark() = screen("archives_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = screen("archives_light_200", dark = false, fontScale = 2f)

    @Test
    fun darkAtTwiceTheTextSize() = screen("archives_dark_200", dark = true, fontScale = 2f)

    @Test
    fun endAtTwiceTheTextSize() =
        screen("archives_end_light_200", dark = false, fontScale = 2f, scrollTo = "Restaurer ${Items.last().name}")

    @Test
    fun oneSectionAlone() = screen("archives_meals_only_dark", dark = true, list = ArchiveList.Read(Items.takeLast(2)))

    @Test
    fun empty() = screen("archives_empty_light", dark = false, list = ArchiveList.Read(emptyList()))

    @Test
    fun emptyAtTwiceTheTextSize() =
        screen("archives_empty_dark_200", dark = true, fontScale = 2f, list = ArchiveList.Read(emptyList()))

    @Test
    fun unreadable() =
        screen("archives_unreadable_light_200", dark = false, fontScale = 2f, list = ArchiveList.Unreadable)

    @Test
    fun failed() = screen("archives_failed_dark_200", dark = true, fontScale = 2f, failures = 1)

    @Test
    fun failedLight() = screen("archives_failed_light", dark = false, failures = 1)

    private fun screen(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        list: ArchiveList = ArchiveList.Read(Items),
        failures: Int = 0,
        scrollTo: String? = null,
    ) {
        compose.captureWholeScreen(
            name = name,
            fontScale = fontScale,
            then = {
                if (scrollTo != null) {
                    compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription(scrollTo))
                }
            },
        ) {
            LowCalcTheme(dark) {
                ArchivesScreen(state = ArchivesUiState(list, failures), onBack = {}, onRestore = {})
            }
        }
    }
}
