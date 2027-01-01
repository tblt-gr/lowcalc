package io.github.tbltgr.lowcalc.feature.settings

import android.content.Intent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val IMPORT = "Importer des aliments"
private const val FAILED = "L’import a échoué. Aucun aliment n’a été ajouté."

/** The row of the import among those of the data, and what is said of it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class DataImportTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen by lazy { DataRouteHost(compose) }

    @Test
    fun theRowPicksAFileOfAnyTypeAndHandsItOver() {
        screen.show()
        screen.says("Depuis un fichier CSV")

        screen.click(IMPORT)

        val asked = screen.picker.asked.single()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.action)
        // A phone may say that a CSV file is plain text, a spreadsheet of Excel or plain bytes.
        assertEquals(listOf("*/*"), asked.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList())
        screen.pick()
        assertEquals(listOf(PICKED_DOCUMENT), screen.filesToImport)
    }

    @Test
    fun aCancelledPickerImportsNothing() {
        screen.show()
        screen.click(IMPORT)

        screen.cancel()

        assertTrue(screen.filesToImport.isEmpty())
        compose.onNodeWithText(IMPORT).assertIsEnabled()
    }

    @Test
    fun aMissingPickerIsSaid() {
        screen.picker.missing = true
        screen.show()

        screen.click(IMPORT)

        screen.says(FAILED)
    }

    @Test
    fun whileFoodsAreAddedTheRowShowsItAndNothingElseStarts() {
        val gate = CompletableDeferred<Unit>()
        screen.show()

        compose.runOnIdle {
            screen.operations.import {
                gate.await()
                2
            }
        }

        compose.onNodeWithText("En cours…", useUnmergedTree = true).assertExists()
        listOf(EXPORT, RESTORE, IMPORT, "Archives").forEach {
            compose.onNodeWithText(it).assertIsNotEnabled()
        }
    }

    @Test
    fun theNumberOfFoodsImportedIsSaidOnce() {
        screen.show()

        compose.runOnIdle { screen.operations.import { 2 } }

        screen.says("2\u00A0aliments importés.")
        screen.leaveAndReturn()
        screen.saysNot("2\u00A0aliments importés.")
    }

    @Test
    fun oneFoodImportedIsSaidInTheSingular() {
        screen.show()

        compose.runOnIdle { screen.operations.import { 1 } }

        screen.says("1\u00A0aliment importé.")
    }

    @Test
    fun aFailedImportSaysThatNothingWasAdded() {
        screen.show()

        compose.runOnIdle { screen.operations.import { error("refused") } }

        screen.says(FAILED)
    }
}
