package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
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

/** The main button of a list: a plus, named by [contentDescription]. */
@Composable
fun AddButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(LowCalcTheme.sizes.touchTarget)
                .clip(LowCalcTheme.shapes.control)
                .background(LowCalcTheme.colors.accent)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_plus),
            contentDescription = contentDescription,
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = LowCalcTheme.colors.onAccent,
        )
    }
}
