package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.component.IconChoice
import io.github.tbltgr.lowcalc.core.designsystem.component.IconOption
import io.github.tbltgr.lowcalc.core.designsystem.component.ScreenHeader
import io.github.tbltgr.lowcalc.core.designsystem.component.SectionLabel
import io.github.tbltgr.lowcalc.core.designsystem.component.SurfaceCard
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** A null [state] is loading: the theme choice is there, with no option shown as chosen. */
@Composable
internal fun SettingsScreen(
    state: SettingsUiState?,
    versionName: String,
    onSelectTheme: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.settings_title))
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LowCalcTheme.spacing.md)
                .padding(top = LowCalcTheme.spacing.xxs, bottom = LowCalcTheme.spacing.md),
        ) {
            SectionLabel(text = stringResource(R.string.settings_theme))
            SurfaceCard {
                IconChoice<ThemeMode?>(
                    options = ThemeMode.entries.map { themeOption(it) },
                    selected = state?.themeMode,
                    onSelect = { mode -> mode?.let(onSelectTheme) },
                )
            }
            Text(
                text = stringResource(R.string.settings_version, versionName),
                modifier = Modifier.fillMaxWidth().padding(top = LowCalcTheme.spacing.xl),
                color = LowCalcTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
                style = LowCalcTheme.typography.caption,
            )
        }
    }
}

@Composable
private fun themeOption(mode: ThemeMode): IconOption<ThemeMode?> =
    when (mode) {
        ThemeMode.SYSTEM -> {
            IconOption(mode, DesignR.drawable.ic_monitor_smartphone, stringResource(R.string.settings_theme_system))
        }

        ThemeMode.LIGHT -> {
            IconOption(mode, DesignR.drawable.ic_sun, stringResource(R.string.settings_theme_light))
        }

        ThemeMode.DARK -> {
            IconOption(mode, DesignR.drawable.ic_moon, stringResource(R.string.settings_theme_dark))
        }
    }
