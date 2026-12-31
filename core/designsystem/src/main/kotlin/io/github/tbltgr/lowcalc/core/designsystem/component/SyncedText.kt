package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/** The text of a field whose value the caller holds, and may give back late. */
internal class SyncedText(
    val field: TextFieldState,
) {
    // Reported and not given back yet: when one comes back, it is not a change of the caller.
    private val reported = ArrayDeque<String>()

    fun report(
        text: String,
        onChange: (String) -> Unit,
    ) {
        reported.addLast(text)
        onChange(text)
    }

    fun receive(value: String) {
        val echo = reported.indexOf(value)
        when {
            field.text.toString() == value -> {
                reported.clear()
            }

            echo >= 0 -> {
                repeat(echo + 1) { reported.removeFirst() }
            }

            else -> {
                reported.clear()
                field.setTextAndPlaceCursorAtEnd(value)
            }
        }
    }
}

@Composable
internal fun rememberSyncedText(value: String): SyncedText {
    val field = rememberTextFieldState(value)
    val text = remember(field) { SyncedText(field) }
    LaunchedEffect(text, value) { text.receive(value) }
    return text
}
