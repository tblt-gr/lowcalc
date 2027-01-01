package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The words of the ticket for a file that cannot be taken. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class ImportTextsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun eachRefusalOfAFileHasItsSentence() {
        val sentences =
            mapOf(
                CsvResult.NotUtf8 to "Ce fichier n’est pas en UTF-8.",
                CsvResult.UnknownColumn("kcal") to "La colonne «\u00A0kcal\u00A0» n’est pas reconnue.",
                CsvResult.MissingColumns to "Les colonnes «\u00A0nom\u00A0» et «\u00A0base\u00A0» sont obligatoires.",
                CsvResult.TooBig to "Ce fichier est trop gros.",
                CsvResult.Unreadable to "Ce fichier n’est pas un CSV lisible.",
            )
        var refused by mutableStateOf<CsvResult.Refused>(CsvResult.NotUtf8)
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ImportScreen(ImportUiState(ImportContent.Refused(refused)), {}, {}, {})
            }
        }

        sentences.forEach { (reason, sentence) ->
            compose.runOnIdle { refused = reason }
            compose.onNodeWithText(sentence).assertExists()
        }
    }
}
