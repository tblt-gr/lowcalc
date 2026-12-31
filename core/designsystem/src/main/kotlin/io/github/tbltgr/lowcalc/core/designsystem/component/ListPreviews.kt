package io.github.tbltgr.lowcalc.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.theme.tabularDigits

private const val BOARD_WIDTH = 360

/** The components of a list, as the screenshot tests and the previews show them. */
@Composable
internal fun ListBoard(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(LowCalcTheme.colors.background)
                .padding(LowCalcTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField("", {}, "Rechercher un aliment", "Effacer", Modifier.weight(1f))
            AddButton("Ajouter un aliment", {})
        }
        SearchField("compote", {}, "Rechercher un aliment", "Effacer")
        SurfaceCard {
            SampleRow("Compote de pommes", formatFigure(40.08, decimals = 2) + " g")
            SampleRow("Pain complet", formatFigure(111.11, decimals = 2) + " g")
            SampleRow("Riz basmati", formatFigure(1234.5, decimals = 2) + " g")
            SampleRow("Soupe maison", formatFigure(null) + " g")
        }
    }
}

/** A food row with both actions, tagged with its name. */
@Composable
internal fun SampleRow(
    name: String,
    figure: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = {},
) {
    SwipeableRow(
        modifier = modifier.testTag(name),
        onClick = onClick,
        startAction = RowAction("Modifier", R.drawable.ic_pencil) {},
        endAction = RowAction("Archiver", R.drawable.ic_archive, destructive = true) {},
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                color = LowCalcTheme.colors.textPrimary,
                style = LowCalcTheme.typography.body,
            )
            Text(
                text = tabularDigits(figure),
                color = LowCalcTheme.colors.textSecondary,
                style = LowCalcTheme.typography.bodyRegular,
            )
        }
    }
}

@Preview(widthDp = BOARD_WIDTH)
@Preview(widthDp = BOARD_WIDTH, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = BOARD_WIDTH, fontScale = 2f)
@Composable
private fun ListBoardPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ListBoard()
    }
}
