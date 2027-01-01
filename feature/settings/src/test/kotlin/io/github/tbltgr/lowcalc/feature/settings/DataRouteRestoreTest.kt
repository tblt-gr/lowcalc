package io.github.tbltgr.lowcalc.feature.settings

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The restore, from the row to what is said at its end. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class DataRouteRestoreTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen by lazy { DataRouteHost(compose) }

    @Test
    fun anyFileCanBePickedToBeRestored() {
        screen.show()

        screen.click(RESTORE)

        val asked = screen.picker.asked.single()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.action)
        assertEquals(listOf("*/*"), asked.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList())
    }

    @Test
    fun theConfirmationSaysTheDateAndTheCounts() {
        screen.show()
        screen.click(RESTORE)

        screen.pick()

        screen.says(QUESTION)
        screen.says(
            "Du 5 janvier 2027\u00A0: 12\u00A0aliments, 3\u00A0repas. Toutes tes données actuelles seront remplacées.",
        )
        assertTrue(screen.backups.restored.isEmpty())
    }

    @Test
    fun confirmedTheDataIsRestoredAndItIsSaid() {
        screen.show()
        screen.click(RESTORE)
        screen.pick()

        screen.click("Restaurer")

        assertEquals(1, screen.backups.restored.size)
        screen.says("Données restaurées.")
        screen.saysNot(QUESTION)
    }

    @Test
    fun cancelledTheConfirmationRestoresNothing() {
        screen.show()
        screen.click(RESTORE)
        screen.pick()

        screen.click("Annuler")

        assertTrue(screen.backups.restored.isEmpty())
        screen.saysNot(QUESTION)
        screen.saysNot("Données restaurées.")
    }

    @Test
    fun aRestoreThatFailsIsSaid() {
        screen.backups.restoreFailure = IllegalStateException("disk is full")
        screen.show()
        screen.click(RESTORE)
        screen.pick()

        screen.click("Restaurer")

        screen.says("La restauration a échoué. Tes données n’ont pas changé.")
    }

    @Test
    fun aFileFromALaterVersionIsRefused() {
        screen.show()
        screen.click(RESTORE)

        screen.pick("recent")

        screen.says(
            "Cette sauvegarde vient d’une version plus récente de LowCalc. " +
                "Mets l’application à jour pour la restaurer.",
        )
    }

    @Test
    fun anotherFileIsRefused() {
        screen.show()
        screen.click(RESTORE)

        screen.pick("broken")

        screen.says("Ce fichier n’est pas une sauvegarde LowCalc lisible. Tes données n’ont pas changé.")
    }

    @Test
    fun aRotationKeepsTheConfirmation() {
        screen.show()
        screen.click(RESTORE)
        screen.pick()

        screen.restoration.emulateSavedInstanceStateRestore()

        screen.says(QUESTION)
        screen.click("Restaurer")
        assertEquals(1, screen.backups.restored.size)
    }
}
