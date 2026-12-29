package io.github.tbltgr.lowcalc.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

private const val BOARD_WIDTH = 360

/** Every component in one column, as the screenshot tests and the previews show them. */
@Composable
internal fun ComponentBoard(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(LowCalcTheme.colors.background)) {
        ScreenHeader(title = "Réglages") {
            Icon(
                painter = painterResource(R.drawable.ic_sliders_horizontal),
                contentDescription = null,
                modifier =
                    Modifier
                        .size(LowCalcTheme.sizes.touchTarget)
                        .wrapContentSize()
                        .size(LowCalcTheme.sizes.icon),
                tint = LowCalcTheme.colors.accent,
            )
        }
        Column(Modifier.padding(horizontal = LowCalcTheme.spacing.md)) {
            SectionLabel(text = "Thème", modifier = Modifier.padding(top = LowCalcTheme.spacing.xxs))
            ThemeChoiceSample()
            SectionLabel(text = "Aliments", modifier = Modifier.padding(top = LowCalcTheme.spacing.lg))
            SurfaceCard {
                EmptyState(title = "Aucun aliment", message = "Ajoute ton premier aliment.")
            }
        }
        EmptyState(
            title = "Rien à afficher pour l’instant",
            message = "Tes repas enregistrés seront ici.",
            modifier = Modifier.padding(bottom = LowCalcTheme.spacing.xs),
        )
    }
}

/** The display choice on its surface. */
@Composable
internal fun ThemeChoiceSample(modifier: Modifier = Modifier) {
    SurfaceCard(modifier) {
        IconChoice(
            options =
                listOf(
                    IconOption("system", R.drawable.ic_monitor_smartphone, "Appareil"),
                    IconOption("light", R.drawable.ic_sun, "Clair"),
                    IconOption("dark", R.drawable.ic_moon, "Sombre"),
                ),
            selected = "light",
            onSelect = {},
        )
    }
}

@Preview(widthDp = BOARD_WIDTH)
@Preview(widthDp = BOARD_WIDTH, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = BOARD_WIDTH, fontScale = 2f)
@Composable
private fun ComponentBoardPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ComponentBoard()
    }
}
