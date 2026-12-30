package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/**
 * Asks to confirm, in a sheet at the bottom of the screen. Back and a tap outside call [onDismiss].
 * The caller takes the sheet away after either lambda. [destructive] sets the confirm button apart.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = true,
) {
    val colors = LowCalcTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        // Whole or not at all: at large text a half open sheet would hide its buttons.
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        shape = LowCalcTheme.shapes.sheet,
        containerColor = colors.surface,
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(LowCalcTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs),
        ) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                color = colors.textPrimary,
                style = LowCalcTheme.typography.title,
            )
            Text(text = message, color = colors.textSecondary, style = LowCalcTheme.typography.bodyRegular)
            EvenRowOrStack(
                modifier = Modifier.fillMaxWidth().padding(top = LowCalcTheme.spacing.sm),
                spacing = LowCalcTheme.spacing.xs,
                // A button whose label would wrap takes the whole width instead.
                wholeLabels = true,
            ) {
                SheetButton(dismissLabel, onDismiss, fill = colors.track, content = colors.textPrimary)
                SheetButton(
                    label = confirmLabel,
                    onClick = onConfirm,
                    fill = if (destructive) colors.destructive else colors.accent,
                    content = if (destructive) colors.surface else colors.onAccent,
                )
            }
        }
    }
}

@Composable
private fun SheetButton(
    label: String,
    onClick: () -> Unit,
    fill: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = LowCalcTheme.sizes.touchTarget),
        shape = LowCalcTheme.shapes.control,
        // Less than the default of Material, so that more labels fit side by side.
        contentPadding = PaddingValues(horizontal = LowCalcTheme.spacing.sm, vertical = LowCalcTheme.spacing.xs),
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = content),
    ) {
        Text(text = label, textAlign = TextAlign.Center, style = LowCalcTheme.typography.body)
    }
}
