package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** As the header of a tab, with the way back before the title. */
@Composable
internal fun SubScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LowCalcTheme.sizes.headerHeight)
                .padding(horizontal = LowCalcTheme.spacing.xxs)
                .padding(top = LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(LowCalcTheme.sizes.touchTarget)) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.settings_back),
                tint = LowCalcTheme.colors.textPrimary,
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(vertical = LowCalcTheme.spacing.xs).semantics { heading() },
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.title,
        )
    }
}
