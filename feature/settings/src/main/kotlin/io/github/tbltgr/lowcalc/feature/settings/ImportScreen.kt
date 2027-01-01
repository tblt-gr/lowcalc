package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.component.Notice
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Composable
internal fun ImportScreen(
    state: ImportUiState,
    onClose: () -> Unit,
    onIncludeDuplicates: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.settings_import)
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                // Covers the tabs while the screens fade into each other.
                .background(LowCalcTheme.colors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .semantics { paneTitle = title },
    ) {
        // Too short to hold the buttons in place under the lines: they scroll with them.
        val scrolled = maxHeight < LowCalcTheme.sizes.shortScreen
        Column(Modifier.fillMaxSize()) {
            SubScreenHeader(title, onClose)
            ImportBody(state, scrolled, onClose, onIncludeDuplicates, onConfirm)
        }
    }
}

@Composable
private fun ImportBody(
    state: ImportUiState,
    scrolled: Boolean,
    onClose: () -> Unit,
    onIncludeDuplicates: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = state.content
    if (content is ImportContent.Ready && !state.writing) {
        ImportPreviewList(
            state = state,
            preview = content.preview,
            scrolled = scrolled,
            onClose = onClose,
            onIncludeDuplicates = onIncludeDuplicates,
            onConfirm = onConfirm,
            modifier = modifier,
        )
    } else {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (content) {
                ImportContent.Reading -> Progress(stringResource(R.string.import_reading))

                is ImportContent.Refused -> Notice(refusalText(content.reason))

                ImportContent.Unavailable -> Notice(stringResource(R.string.import_unavailable))

                // Only reached while the foods are added.
                is ImportContent.Ready -> Progress(stringResource(R.string.import_writing))
            }
        }
    }
}

@Composable
private fun Progress(
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            color = LowCalcTheme.colors.accent,
            strokeWidth = LowCalcTheme.sizes.indicator,
        )
        Text(
            text = message,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = LowCalcTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.body,
        )
    }
}
