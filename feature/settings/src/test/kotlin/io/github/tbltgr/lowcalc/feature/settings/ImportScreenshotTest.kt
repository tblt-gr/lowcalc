package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollToNode
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.parseFoodCsv
import io.github.tbltgr.lowcalc.core.domain.importing.planImport
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Made-up foods, with a line of each kind.
private const val FILE =
    "nom;energie_kcal;proteines_g;glucides_g;lipides_g;code_barres;base\n" +
        "Galette inventée;250;5;30;12;;100g\n" +
        "Velouté imaginaire aux légumes anciens de la vallée des nuages;40;;;;;100ml\n" +
        "Barre fictive;900;10;50;10;;pièce\n" +
        "Galette inventée;250;5;30;12;;100g\n" +
        "Boisson supposée;;;;;3,01E+12;100ml\n" +
        "Pain rêvé;-;;;;;100g\n"

private fun ready(
    file: String = FILE,
    include: Boolean = false,
): ImportContent.Ready {
    val rows = (parseFoodCsv(file.toByteArray()) as CsvResult.Rows).rows
    return ImportContent.Ready(ImportPreview(planImport(rows, existing = emptyList()), include))
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ImportScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = screen("import_light", dark = false)

    @Test
    fun dark() = screen("import_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = screen("import_light_200", dark = false, fontScale = 2f)

    @Test
    fun darkAtTwiceTheTextSize() = screen("import_dark_200", dark = true, fontScale = 2f)

    @Test
    fun endAtTwiceTheTextSize() =
        screen("import_end_light_200", dark = false, fontScale = 2f, scrollTo = "Ligne 2\u00A0: Galette inventée")

    @Test
    fun duplicatesIncluded() =
        screen("import_duplicates_dark", dark = true, state = ImportUiState(ready(include = true)))

    @Test
    fun nothingToImport() = screen("import_nothing_light", dark = false, state = ImportUiState(ready("nom;base\n")))

    @Test
    fun changed() = screen("import_changed_dark_200", dark = true, 2f, ImportUiState(ready(), changes = 1))

    @Test
    fun shortScreen() = screen("import_short_light", dark = false, landscape = true)

    @Test
    fun buttonsOfAShortScreen() =
        screen("import_short_actions_dark_200", dark = true, 2f, scrollTo = "Annuler", landscape = true)

    @Test
    fun reading() = screen("import_reading_light", dark = false, state = ImportUiState(), spinning = true)

    @Test
    fun writing() =
        screen("import_writing_dark_200", dark = true, 2f, ImportUiState(ready(), writing = true), spinning = true)

    @Test
    fun refused() =
        screen(
            "import_refused_light_200",
            dark = false,
            fontScale = 2f,
            state = ImportUiState(ImportContent.Refused(CsvResult.UnknownColumn("calories"))),
        )

    private fun screen(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        state: ImportUiState = ImportUiState(ready()),
        scrollTo: String? = null,
        landscape: Boolean = false,
        spinning: Boolean = false,
    ) {
        if (landscape) RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-xhdpi")
        compose.captureWholeScreen(
            name = name,
            fontScale = fontScale,
            spinning = spinning,
            then = {
                if (scrollTo != null) compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(scrollTo))
            },
        ) {
            LowCalcTheme(dark) {
                ImportScreen(state = state, onClose = {}, onIncludeDuplicates = {}, onConfirm = {})
            }
        }
    }
}
