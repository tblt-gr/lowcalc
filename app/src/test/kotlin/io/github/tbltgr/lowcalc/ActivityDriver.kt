package io.github.tbltgr.lowcalc

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/*
 * Drives an activity without the Compose test rule, for what happens while the splash screen holds
 * the frames: the clock of the rule only moves once the main thread is idle, which it then never is.
 * Without the rule, the app recomposes frame after frame, as it does on a phone.
 */

/**
 * Closes the activity, then lets the frames still due run. Compose has one dispatcher for the whole
 * process: a frame it asked for and never got, because Robolectric cleared the queue between two
 * tests, would leave it waiting for ever in the next one.
 */
internal fun ActivityController<out ComponentActivity>.closeAndDrain() {
    close()
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}

/** Whether the next frame would be held back, leaving the splash screen in place. */
internal fun ComponentActivity.holdsFrames(): Boolean =
    findViewById<View>(android.R.id.content).viewTreeObserver.dispatchOnPreDraw()

private fun View.composeRoot(): RootForTest? =
    this as? RootForTest ?: (this as? ViewGroup)?.children?.firstNotNullOfOrNull { it.composeRoot() }

/** What the screen says, and before it what a sheet over it says: a sheet has a window of its own. */
internal fun ComponentActivity.nodes(): List<SemanticsNode> =
    listOfNotNull(ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window, window).flatMap {
        it.decorView
            .composeRoot()
            ?.semanticsOwner
            ?.getAllSemanticsNodes(mergingEnabled = true)
            .orEmpty()
    }

private fun SemanticsNode.says(text: String) =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { text in it.text }

internal fun ComponentActivity.node(text: String): SemanticsNode? = nodes().firstOrNull { it.says(text) }

/** A screen title says the same as its tab: any node that says [text] may be the selected one. */
internal fun ComponentActivity.isSelected(text: String): Boolean =
    nodes().any { it.says(text) && it.config.getOrNull(SemanticsProperties.Selected) == true }

internal fun ComponentActivity.tap(text: String) {
    val node = checkNotNull(node(text)) { "Nothing says $text" }
    runOnUiThread { check(checkNotNull(node.config[SemanticsActions.OnClick].action).invoke()) }
    shadowOf(Looper.getMainLooper()).idle()
}

/**
 * Fails the test if the main thread stays busy for too long, which is what a splash screen that never
 * gives way does: its held frames would otherwise keep [await] and Robolectric waiting for ever.
 * The pause makes the limit one of real time too, as the database answers from another thread.
 */
class GiveUpRule : ExternalResource() {
    private val main = Handler(Looper.getMainLooper())
    private var ticks = 0

    private val tick =
        object : Runnable {
            override fun run() {
                check(++ticks < MAX_TICKS) { "The main thread never became idle" }
                Thread.sleep(TICK_PAUSE_MILLIS)
                main.postDelayed(this, TICK_MILLIS)
            }
        }

    override fun before() {
        main.postDelayed(tick, TICK_MILLIS)
    }

    override fun after() = main.removeCallbacks(tick)

    private companion object {
        const val TICK_MILLIS = 100L
        const val TICK_PAUSE_MILLIS = 20L
        const val MAX_TICKS = 500
    }
}

/** Waits for what another thread, that of the database, brings to the main one. */
internal fun await(
    what: String,
    condition: () -> Boolean,
) {
    repeat(500) {
        shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        Thread.sleep(10)
    }
    error("Still not $what")
}
