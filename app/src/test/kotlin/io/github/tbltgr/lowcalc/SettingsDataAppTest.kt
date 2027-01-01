package io.github.tbltgr.lowcalc

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import io.github.tbltgr.lowcalc.core.designsystem.theme.DarkColors
import io.github.tbltgr.lowcalc.core.designsystem.theme.LightColors
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

// Made-up data: a dark theme, an archived food and an archived meal that share their id.
private const val BACKUP = """
{"format":"lowcalc-backup","version":1,"appVersion":"0.2.0","createdAt":"2027-01-05T09:00:00Z",
 "profile":{"weightKg":null,"bodyFat":null,"targetBodyFat":null,"activity":null,"themeMode":"DARK"},
 "foods":[{"id":1,"name":"Flocons","base":"G100","barcode":null,
   "nutrients":{"energy":370,"protein":13,"carbs":60,"fat":7},"origin":"MANUAL",
   "createdAt":"2027-01-01T08:00:00Z","updatedAt":"2027-01-01T08:00:00Z",
   "archivedAt":"2027-01-03T08:00:00Z"}],
 "meals":[{"id":1,"name":"Porridge","createdAt":"2027-01-02T08:00:00Z",
   "updatedAt":"2027-01-02T08:00:00Z","archivedAt":"2027-01-03T08:00:00Z",
   "items":[{"foodId":1,"quantity":80}]}]}
"""

/** The real app, with its database: a file is picked, restored, and its archives brought back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fr-rFR-notnight")
class SettingsDataAppTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private lateinit var controller: ActivityController<MainActivity>

    private val activity get() = controller.get()

    private val document = Uri.parse("content://documents/backup")

    @After
    fun close() {
        controller.closeAndDrain()
    }

    private fun SemanticsNode.isExactly(text: String) =
        config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } ||
            text in config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun find(text: String) = activity.nodes().firstOrNull { it.isExactly(text) }

    private fun shows(text: String) = await("showing $text") { find(text) != null }

    /** Taps the button that says [text], or else the node that does: a sheet has its title too. */
    private fun click(text: String) {
        shows(text)
        val node =
            activity.nodes().first { it.isExactly(text) && SemanticsActions.OnClick in it.config }
        activity.runOnUiThread { check(checkNotNull(node.config[SemanticsActions.OnClick].action).invoke()) }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun answerPicker() {
        val picker = shadowOf(activity).nextStartedActivityForResult
        activity.runOnUiThread {
            shadowOf(activity).receiveResult(picker.intent, Activity.RESULT_OK, Intent().setData(document))
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun restoreTheBackup() {
        shadowOf(activity.contentResolver).registerInputStream(document, BACKUP.byteInputStream())
        click("Restaurer une sauvegarde")
        answerPicker()
        shows("Du 5 janvier 2027\u00A0: 1\u00A0aliment, 1\u00A0repas. Toutes tes données actuelles seront remplacées.")
        click("Restaurer")
        shows("Données restaurées.")
    }

    private fun launch() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Réglages")
    }

    private val windowColor get() = (activity.window.decorView.background as ColorDrawable).color

    @Test
    fun aRestoreShowsTheThemeOfTheFileAtOnce() {
        launch()
        assertEquals(LightColors.background.toArgb(), windowColor)

        restoreTheBackup()

        await("in the dark theme of the file") { windowColor == DarkColors.background.toArgb() }
    }

    @Test
    fun theMessageOfARestoreStaysThroughARecreation() {
        launch()
        restoreTheBackup()

        controller.recreate()

        shows("Données restaurées.")
    }

    @Test
    fun theArchivedFoodAndMealAreRestoredFromTheArchives() {
        launch()
        restoreTheBackup()

        click("Archives")
        shows("Flocons")
        shows("Porridge")
        listOf("Flocons", "Porridge").forEach { name ->
            click("Restaurer $name")
            await("without $name") { find("Restaurer $name") == null }
        }
        shows("Aucune archive")

        click("Retour")
        shows("Exporter une sauvegarde")
    }

    @Test
    fun theExportWritesTheRestoredData() {
        launch()
        restoreTheBackup()
        val written = ByteArrayOutputStream()
        shadowOf(activity.contentResolver).registerOutputStream(document, written)

        click("Exporter une sauvegarde")
        click("Exporter")
        answerPicker()
        shows("Sauvegarde enregistrée.")

        assertTrue(written.toString(), "\"Flocons\"" in written.toString() && "\"Porridge\"" in written.toString())
    }
}
