package io.github.tbltgr.lowcalc

import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.children
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

// Longer than the fade between two screens.
private const val FADE_MILLIS = 500L

/** The real app, its database and its view models, driven without the rule, as the activity tests are. */
internal class FoodFormDriver {
    lateinit var controller: ActivityController<MainActivity>

    val activity: MainActivity get() = controller.get()

    fun launch() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        await("showing the tabs") { activity.node("Réglages") != null }
    }

    fun rotate() {
        controller.recreate()
        settle()
    }

    /** As the system does with an app it ends in the background: only what was saved comes back. */
    fun killAndRestart() {
        val saved = Bundle()
        controller.saveInstanceState(saved)
        // Through a parcel, as it would leave the process, and at once: ending the activity here clears
        // what a screen saved from the maps that the bundle still holds.
        val parcel = Parcel.obtain()
        parcel.writeBundle(saved)
        controller.pause().stop().destroy()
        parcel.setDataPosition(0)
        val back = checkNotNull(parcel.readBundle(javaClass.classLoader))
        parcel.recycle()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(back)
        await("showing a screen") { nodes().isNotEmpty() }
        settle()
    }

    fun back() {
        activity.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FADE_MILLIS))

    // A sheet has a window of its own, over that of the activity.
    private fun nodes(): List<SemanticsNode> {
        val sheet = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }
        val window = sheet?.window ?: activity.window
        return window.decorView
            .composeRoot()
            ?.semanticsOwner
            ?.getAllSemanticsNodes(mergingEnabled = true)
            .orEmpty()
    }

    private fun texts(node: SemanticsNode) =
        node.config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }

    private fun descriptions(node: SemanticsNode) =
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    fun says(text: String): Boolean = nodes().any { node -> texts(node).any { text in it } }

    fun describes(start: String): Boolean = nodes().any { node -> descriptions(node).any { it.startsWith(start) } }

    /** The whole sentence of what is described and starts with [start], a row of the list for instance. */
    fun description(start: String): String? = nodes().flatMap(::descriptions).firstOrNull { it.startsWith(start) }

    fun await(text: String) = await("saying $text") { says(text) }

    /** Taps what says or describes exactly [label], or a row of the list by the start of its sentence. */
    fun tap(label: String) {
        await("able to tap $label") { tappable(label) != null }
        val node = checkNotNull(tappable(label))
        activity.runOnUiThread { check(checkNotNull(node.config[SemanticsActions.OnClick].action).invoke()) }
        settle()
    }

    private fun tappable(label: String) =
        nodes().firstOrNull { node ->
            SemanticsActions.OnClick in node.config &&
                (label in texts(node) || descriptions(node).any { it == label || it.startsWith("$label, ") })
        }

    private fun field(label: String) =
        checkNotNull(nodes().firstOrNull { SemanticsActions.SetText in it.config && label in texts(it) }) {
            "No field $label"
        }

    fun type(
        label: String,
        text: String,
    ) {
        val node = field(label)
        activity.runOnUiThread {
            check(checkNotNull(node.config[SemanticsActions.SetText].action).invoke(AnnotatedString(text)))
        }
        settle()
    }

    fun typed(label: String): String = field(label).config[SemanticsProperties.EditableText].text
}

private fun View.composeRoot(): RootForTest? =
    this as? RootForTest ?: (this as? ViewGroup)?.children?.firstNotNullOfOrNull { it.composeRoot() }

/** A second connection to the database of the app, to put rows in it and to read them back. */
internal fun <T> database(use: (SQLiteConnection) -> T): T {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val connection = BundledSQLiteDriver().open(application.getDatabasePath("lowcalc.db").path)
    return try {
        use(connection)
    } finally {
        connection.close()
    }
}
