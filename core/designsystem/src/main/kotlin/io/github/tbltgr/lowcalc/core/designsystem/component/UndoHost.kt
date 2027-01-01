package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 5_000L

/**
 * Shows the message of [state] with its undo button, for 5 seconds or for as long as the
 * accessibility settings of the system ask. It appears and goes without moving.
 */
@Composable
fun UndoHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val data = state.currentSnackbarData ?: return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data, accessibility) {
        delay(accessibility.undoMillis())
        data.dismiss()
    }
    UndoMessage(data, modifier)
}

/** How long the message stays: 5 s, or longer when the accessibility settings ask for it. */
internal fun AccessibilityManager?.undoMillis(): Long =
    this?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = UNDO_MILLIS,
        containsIcons = false,
        containsText = true,
        containsControls = true,
    ) ?: UNDO_MILLIS

@Composable
private fun UndoMessage(
    data: SnackbarData,
    modifier: Modifier = Modifier,
) {
    // The roles of the Material theme that are inverted from ours, to stand out from the screen.
    val inverse = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(LowCalcTheme.spacing.md)
                .clip(LowCalcTheme.shapes.control)
                .background(inverse.inverseSurface)
                // Takes the touches, so that none reaches what the message covers.
                .pointerInput(Unit) {}
                .padding(start = LowCalcTheme.spacing.md, end = LowCalcTheme.spacing.xxs)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    dismiss {
                        data.dismiss()
                        true
                    }
                },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = data.visuals.message,
            modifier = Modifier.weight(1f).padding(vertical = LowCalcTheme.spacing.sm),
            color = inverse.inverseOnSurface,
            style = LowCalcTheme.typography.bodyRegular,
        )
        data.visuals.actionLabel?.let { label ->
            TextButton(
                onClick = data::performAction,
                modifier = Modifier.heightIn(min = LowCalcTheme.sizes.touchTarget),
                shape = LowCalcTheme.shapes.control,
                colors = ButtonDefaults.textButtonColors(contentColor = inverse.inversePrimary),
            ) {
                Text(text = label, style = LowCalcTheme.typography.body)
            }
        }
    }
}
