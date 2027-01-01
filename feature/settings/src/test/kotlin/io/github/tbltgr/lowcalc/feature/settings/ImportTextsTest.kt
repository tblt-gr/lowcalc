package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.CsvRow
import io.github.tbltgr.lowcalc.core.domain.importing.RejectionReason
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The words for a file that cannot be taken, and for what a preview cannot say. */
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

    @Test
    fun foodsThatCannotBeReadAreSaid() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ImportScreen(ImportUiState(ImportContent.Unavailable), {}, {}, {})
            }
        }

        compose.onNodeWithText("Tes aliments n’ont pas pu être lus.").assertExists()
    }

    @Test
    fun eachValueIsNamedInFrench() {
        val words =
            mapOf(
                Nutrient.ENERGY to "énergie",
                Nutrient.PROTEIN to "protéines",
                Nutrient.CARBS to "glucides",
                Nutrient.FAT to "lipides",
                Nutrient.FIBER to "fibres",
                Nutrient.SALT to "sel",
                Nutrient.SUGAR to "sucre total",
                Nutrient.FREE_SUGAR to "sucre libre",
            )
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column {
                    words.keys.forEach { Text(lineText(CsvRow.Rejected(2, RejectionReason.UnreadableNumber(it)))) }
                }
            }
        }

        assertEquals(Nutrient.entries.toSet(), words.keys)
        words.values.forEach {
            compose.onNodeWithText("Ligne 2\u00A0: nombre illisible ou négatif ($it)").assertExists()
        }
    }
}
