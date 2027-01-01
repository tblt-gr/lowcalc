package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A cross, named by [contentDescription]: closes a screen that is not gone back from, or clears a field. */
@Composable
fun CrossButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(LowCalcTheme.sizes.touchTarget)
                .clip(LowCalcTheme.shapes.control)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_x),
            contentDescription = contentDescription,
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = LowCalcTheme.colors.textSecondary,
        )
    }
}
