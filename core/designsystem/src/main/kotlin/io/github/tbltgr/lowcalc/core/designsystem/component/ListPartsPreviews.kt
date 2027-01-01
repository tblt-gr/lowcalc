package io.github.tbltgr.lowcalc.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

private const val BOARD_WIDTH = 360

/** The parts the lists share, as the screenshot tests and the previews show them. */
@Composable
internal fun ListPartsBoard(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(LowCalcTheme.colors.background)
                .padding(bottom = LowCalcTheme.spacing.md),
    ) {
        FailureLine(message = "L’opération n’a pas abouti. Réessaie.", failures = 1)
        ListCard(
            items = listOf("Compote de pommes", "Soupe maison"),
            key = { it },
            scrollKey = "",
            modifier = Modifier.padding(LowCalcTheme.spacing.md),
        ) { name ->
            Column(Modifier.fillMaxWidth().padding(LowCalcTheme.spacing.md)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm)) {
                    Figure("68 kcal")
                    Figure("13 g", icon = R.drawable.ic_drumstick)
                    Figure("60 g", icon = R.drawable.ic_wheat)
                    Figure("– g", icon = R.drawable.ic_droplet)
                }
                Figure(name)
            }
        }
        Notice("Aucun résultat pour « quinoa »")
    }
}

@Preview(widthDp = BOARD_WIDTH)
@Preview(widthDp = BOARD_WIDTH, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = BOARD_WIDTH, fontScale = 2f)
@Composable
private fun ListPartsBoardPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ListPartsBoard()
    }
}
