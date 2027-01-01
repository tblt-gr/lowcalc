package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import io.github.tbltgr.lowcalc.screenshot.captureScreenshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FieldScreenshotTest {
    @Test
    fun light() = board("fields_light", dark = false)

    @Test
    fun dark() = board("fields_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = board("fields_light_200", dark = false, fontScale = 2f)

    @Test
    fun darkAtTwiceTheTextSize() = board("fields_dark_200", dark = true, fontScale = 2f)

    private fun board(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        // All of it in one image.
        RuntimeEnvironment.setQualifiers(if (fontScale > 1f) "+h1800dp" else "+h1100dp")
        captureScreenshot(name, fontScale) {
            LowCalcTheme(dark) { Board() }
        }
    }

    @Composable
    private fun Board() {
        val grams = FieldUnit("g", "grammes")
        Column(
            Modifier.background(LowCalcTheme.colors.background).padding(LowCalcTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.md),
        ) {
            EntryField("Compote de pommes et de poires sans sucres ajoutés", {}, "Nom de l’aliment")
            FigureField("", {}, "Protéines", grams, "inconnu", icon = R.drawable.ic_drumstick)
            FigureField("12,5", {}, "Glucides", grams, "inconnu", icon = R.drawable.ic_wheat)
            FigureField(
                value = "101",
                onValueChange = {},
                label = "Lipides",
                unit = grams,
                placeholder = "inconnu",
                icon = R.drawable.ic_droplet,
                error = "Au plus 100 g pour 100 g.",
            )
            val options = listOf("Aucun", "Tout", "Valeur")
            TextChoice("Dont sucre libre", options.map { TextOption(it, it) }, "Tout", {})
            TextChoice("Valeurs pour", options.map { TextOption(it, it, enabled = false) }, "Aucun", {})
            TextChoice<String>(
                label = "Dont sucre libre",
                options = options.map { TextOption(it, it) },
                selected = null,
                onSelect = {},
                error = "Indique le sucre total pour choisir « Tout ».",
            )
            SaidText("Un repas utilise cet aliment.")
            FormButton("Enregistrer", {}, kind = FormButtonKind.MAIN)
            FormButton("Créer une copie", {})
            FormButton("Archiver", {}, kind = FormButtonKind.DESTRUCTIVE)
            FormButton("Enregistrer", {}, kind = FormButtonKind.MAIN, enabled = false)
            CrossButton("Fermer", {})
        }
    }
}
