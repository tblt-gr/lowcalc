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
import java.io.IOException
import java.time.LocalDate
import java.util.TimeZone

/** The rows, the export, and what holds while something runs. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class DataRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen by lazy { DataRouteHost(compose) }

    @Test
    fun theSectionShowsItsThreeRows() {
        screen.show()

        screen.says("Données")
        screen.says("Un fichier à garder où tu veux, non chiffré")
        screen.says("Remplace les données actuelles")
        screen.says("Repas et aliments à restaurer")

        screen.click("Archives")
        assertEquals(1, screen.openedArchives)
    }

    @Test
    fun theExportWarnsThatTheFileIsNotEncryptedBeforeThePicker() {
        screen.show()

        screen.click(EXPORT)

        screen.says("Le fichier n’est pas chiffré\u00A0: garde-le dans un endroit sûr.")
        assertTrue(screen.picker.asked.isEmpty())
        screen.click("Annuler")
        assertTrue(screen.picker.asked.isEmpty())
        screen.saysNot("Exporter")
    }

    @Test
    fun confirmedTheExportAsksForAJsonFileNamedAfterTheDayOfThePhone() {
        // A zone far enough from UTC that the day differs for most of the hours.
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        try {
            screen.show()

            screen.export()

            val asked = screen.picker.asked.single()
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, asked.action)
            assertEquals("application/json", asked.type)
            assertEquals("lowcalc-${LocalDate.now()}.json", asked.getStringExtra(Intent.EXTRA_TITLE))
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun theBackupSavedIsSaid() {
        screen.show()
        screen.export()

        screen.pick("")

        screen.says("Sauvegarde enregistrée.")
    }

    @Test
    fun anExportThatFailsIsSaidAndNeverSaidSaved() {
        screen.documents.closeFailure = IOException("refused")
        screen.show()
        screen.export()

        screen.pick("")

        screen.says("La sauvegarde n’a pas pu être enregistrée.")
        screen.saysNot("Sauvegarde enregistrée.")
    }

    @Test
    fun aBrokenFileThatStaysIsSaidUnusable() {
        screen.documents.writeFailure = IOException("no space left")
        screen.documents.keepsDocuments = true
        screen.show()
        screen.export()

        screen.pick("")

        screen.says("La sauvegarde n’a pas pu être enregistrée. Le fichier est inutilisable, supprime-le.")
    }

    @Test
    fun anEarlierBackupLostIsSaid() {
        screen.documents.writeFailure = IOException("no space left")
        screen.show()
        screen.export()

        screen.pick("last week")

        screen.says(
            "La sauvegarde n’a pas pu être enregistrée, et l’ancienne sauvegarde de ce fichier est perdue. " +
                "Exporte vers un nouveau fichier.",
        )
    }

    @Test
    fun anEarlierBackupLostWithItsBrokenFileLeftSaysBoth() {
        screen.documents.writeFailure = IOException("no space left")
        screen.documents.keepsDocuments = true
        screen.show()
        screen.export()

        screen.pick("last week")

        screen.says(
            "La sauvegarde n’a pas pu être enregistrée, et l’ancienne sauvegarde de ce fichier est perdue. " +
                "Le fichier est inutilisable, supprime-le, puis exporte vers un nouveau fichier.",
        )
    }

    @Test
    fun anEarlierBackupThatMayBeLostIsSaidSo() {
        screen.documents.givesSize = false
        screen.documents.writeFailure = IOException("no space left")
        screen.show()
        screen.export()

        screen.pick("")

        screen.says(
            "La sauvegarde n’a pas pu être enregistrée. Si ce fichier contenait une ancienne sauvegarde, " +
                "elle est perdue. Exporte vers un nouveau fichier.",
        )
    }

    @Test
    fun aCancelledPickerDoesNothing() {
        screen.show()
        screen.export()
        screen.cancel()
        screen.click(RESTORE)
        screen.cancel()

        assertEquals(0, screen.backups.exports)
        screen.saysNot(QUESTION)
        screen.saysNot("La sauvegarde n’a pas pu être enregistrée.")
        compose.onNodeWithText(EXPORT).assertIsEnabled()
        // And the next tap opens it again.
        screen.click(RESTORE)
        assertEquals(3, screen.picker.asked.size)
    }

    @Test
    fun aSecondTapDoesNotOpenASecondPicker() {
        screen.show()

        screen.click(RESTORE)
        screen.click(RESTORE)
        screen.click(EXPORT)

        assertEquals(1, screen.picker.asked.size)
        screen.saysNot("Exporter")
    }

    @Test
    fun aMissingPickerIsSaid() {
        screen.picker.missing = true
        screen.show()

        screen.export()
        screen.says("La sauvegarde n’a pas pu être enregistrée.")

        screen.click(RESTORE)
        screen.says("La restauration a échoué. Tes données n’ont pas changé.")
    }

    @Test
    fun aRotationWhileThePickerIsOpenKeepsWhatItAnswers() {
        screen.show()
        screen.click(RESTORE)

        screen.restoration.emulateSavedInstanceStateRestore()
        screen.pick()

        screen.says(QUESTION)
    }

    @Test
    fun aRotationWhileThePickerIsOpenStillOpensNoSecondOne() {
        screen.show()
        screen.click(RESTORE)

        screen.restoration.emulateSavedInstanceStateRestore()
        screen.click(RESTORE)

        assertEquals(1, screen.picker.asked.size)
    }

    @Test
    fun aRotationKeepsTheSheetOfTheExport() {
        screen.show()
        screen.click(EXPORT)

        screen.restoration.emulateSavedInstanceStateRestore()

        screen.click("Exporter")
        assertEquals(1, screen.picker.asked.size)
    }

    @Test
    fun whileTheBackupIsWrittenItsRowShowsItAndNothingElseStarts() {
        screen.backups.exportGate = CompletableDeferred()
        screen.show()
        screen.export()

        screen.pick("")

        assertBusy(EXPORT)
    }

    @Test
    fun whileAFileIsReadItsRowShowsItAndNothingElseStarts() {
        screen.backups.readGate = CompletableDeferred()
        screen.show()
        screen.click(RESTORE)

        screen.pick()

        assertBusy(RESTORE)
    }

    private fun assertBusy(row: String) {
        compose.onNodeWithText(row).assertIsNotEnabled()
        compose.onNodeWithText("En cours…", useUnmergedTree = true).assertExists()
        listOf(EXPORT, RESTORE, "Archives").forEach {
            compose.onNodeWithText(it).assertIsNotEnabled()
            screen.click(it)
        }
        assertEquals(1, screen.picker.asked.size)
        assertEquals(0, screen.openedArchives)
        screen.saysNot("Exporter")
    }
}
