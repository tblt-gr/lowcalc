package io.github.tbltgr.lowcalc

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
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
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

private fun ComponentActivity.nodes(): List<SemanticsNode> =
    window.decorView
        .composeRoot()
        ?.semanticsOwner
        ?.getAllSemanticsNodes(mergingEnabled = true)
        .orEmpty()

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
