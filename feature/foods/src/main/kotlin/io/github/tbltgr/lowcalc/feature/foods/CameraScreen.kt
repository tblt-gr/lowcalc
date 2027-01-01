package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.component.CrossButton
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

// A barcode is wider than it is high.
private const val FRAME_RATIO = 1.6f

/**
 * The view of the camera between its title and what to do. The texts and the cross are on the background of the
 * theme, not over the image, so that they are read whatever the camera sees.
 */
@Composable
internal fun CameraScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable (Modifier) -> Unit,
) {
    val title = stringResource(R.string.scan_title)
    Column(
        modifier
            .fillMaxSize()
            .background(LowCalcTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .semantics { paneTitle = title },
    ) {
        ScreenHeader(title = title) {
            CrossButton(stringResource(R.string.scan_close), onClick = onClose)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
            preview(Modifier.fillMaxSize())
            ScanFrame()
        }
        Text(
            text = stringResource(R.string.scan_instruction),
            modifier = Modifier.fillMaxWidth().padding(LowCalcTheme.spacing.md),
            color = LowCalcTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.body,
        )
    }
}

/** Where to put the code: a dark line beside a light one, so that the frame shows over any image. */
@Composable
private fun ScanFrame(modifier: Modifier = Modifier) {
    val line = LowCalcTheme.sizes.indicator
    val shape = LowCalcTheme.shapes.control
    Box(
        modifier
            .padding(LowCalcTheme.spacing.xl)
            .aspectRatio(FRAME_RATIO)
            .border(line, LowCalcTheme.colors.textPrimary, shape)
            .padding(line)
            .border(line, LowCalcTheme.colors.background, shape),
    )
}
