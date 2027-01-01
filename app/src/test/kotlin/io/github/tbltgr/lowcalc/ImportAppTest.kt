package io.github.tbltgr.lowcalc

import android.app.Activity
import android.content.Intent
import android.net.Uri
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ROW = "Importer des aliments"
private const val CONFIRM = "Importer 1\u00A0aliment"
private const val NAME = "Galette inventée"

// Made-up food with its energy alone: it is imported to be completed.
private const val FILE = "nom;energie_kcal;base\n$NAME;250;100g\n"

/** The import in the real app: the picked file, the route, the database, and the form that completes a food. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ImportAppTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private val app = FoodFormDriver()

    // As a file provider writes one: what a route must carry without changing it.
    private val document =
        Uri.parse(
            "content://documents/document/primary%3ADownload%2Fmes%20aliments%20%26%20co?a=1&b=%2B",
        )

    @After
    fun close() {
        app.controller.closeAndDrain()
    }

    private fun onSettings() {
        app.launch()
        shadowOf(app.activity.contentResolver).registerInputStreamSupplier(document) { FILE.byteInputStream() }
        app.tap("Réglages")
    }

    private fun askForTheFile(): Intent {
        app.tap(ROW)
        return shadowOf(app.activity).nextStartedActivityForResult.intent
    }

    private fun pickTheFile() {
        val picker = askForTheFile()
        app.activity.runOnUiThread {
            shadowOf(app.activity).receiveResult(picker, Activity.RESULT_OK, Intent().setData(document))
        }
        app.settle()
        app.await(CONFIRM)
    }

    @Test
    fun anImportedFoodIsCompletedInItsFormAndLosesItsMark() {
        onSettings()
        pickTheFile()
        assertEquals(0L, foodCount())

        app.tap(CONFIRM)

        app.await("1\u00A0aliment importé.")
        assertEquals("IMPORT", foodRow(1)["origin"])
        app.tap("Aliments")
        await("listed as incomplete") { app.description("$NAME, ")?.endsWith("À compléter") == true }
        app.tap(NAME)
        app.await("Modifier un aliment")
        assertEquals("250", app.typed("Énergie"))
        app.type("Protéines", "5")
        app.type("Glucides", "30")
        app.type("Lipides", "12")
        app.tap("Enregistrer")

        await("listed as complete") {
            app.description("$NAME, ")?.contains("À compléter") == false && !app.says("Modifier un aliment")
        }
        assertEquals("IMPORT", foodRow(1)["origin"])
    }

    @Test
    fun thePreviewComesBackAfterARotationAndAfterTheProcessDied() {
        onSettings()
        pickTheFile()

        app.rotate()
        app.await(CONFIRM)
        app.killAndRestart()
        shadowOf(app.activity.contentResolver).registerInputStreamSupplier(document) { FILE.byteInputStream() }

        app.await(CONFIRM)
        assertEquals(0L, foodCount())
        app.tap("Annuler")
        app.await("Depuis un fichier CSV")
        assertEquals(0L, foodCount())
    }

    @Test
    fun aFilePickedAfterTheProcessDiedIsStillPreviewed() {
        onSettings()
        app.tap(ROW)
        val picker = shadowOf(app.activity).nextStartedActivityForResult

        app.killAndRestart()
        shadowOf(app.activity.contentResolver).registerInputStreamSupplier(document) { FILE.byteInputStream() }
        app.activity.runOnUiThread {
            app.activity.activityResultRegistry
                .dispatchResult(picker.requestCode, Activity.RESULT_OK, Intent().setData(document))
        }
        app.settle()

        app.await(CONFIRM)
    }

    // Written by another connection, which the preview is not told of: "Importer" reads the foods again.
    @Test
    fun aFoodAddedSinceThePreviewIsShownBeforeAnythingIsImported() {
        onSettings()
        pickTheFile()
        insertFood(1, NAME, listOf(250.0, 5.0, 30.0, 12.0, null, null, null, null))

        app.tap(CONFIRM)

        app.await("Tes aliments ont changé depuis l’aperçu.")
        app.await("Importer 0\u00A0aliment")
        assertEquals(1L, foodCount())
        assertTrue(app.says("Ligne 2\u00A0: $NAME"))
        assertFalse(app.says("importé."))
    }
}
