package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val Themes = mapOf(true to DarkColors, false to LightColors)

@RunWith(RobolectricTestRunner::class)
class MaterialMappingTest {
    // Material picks the content colour by matching the fill with a role, and several roles share a value.
    @Test
    fun everyFillGetsItsContentColour() {
        Themes.forEach { (dark, c) ->
            val expected =
                mapOf(
                    c.background to c.textPrimary,
                    c.surface to c.textPrimary,
                    c.track to c.textPrimary,
                    c.accent to c.onAccent,
                    c.destructive to c.surface,
                    c.textPrimary to c.background,
                )

            val actual = readInTheme(dark) { expected.mapValues { (fill, _) -> contentColorFor(fill) } }

            assertEquals("dark=$dark", expected, actual)
        }
    }

    @Test
    fun surfacesAndCardsWriteInThePrimaryTextColour() {
        Themes.forEach { (dark, c) ->
            val seen = mutableMapOf<String, Color>()
            compose {
                LowCalcTheme(dark) {
                    Surface { seen["Surface"] = LocalContentColor.current }
                    Card { seen["Card"] = LocalContentColor.current }
                    ElevatedCard { seen["ElevatedCard"] = LocalContentColor.current }
                    OutlinedCard { seen["OutlinedCard"] = LocalContentColor.current }
                }
            }

            assertEquals("dark=$dark", seen.mapValues { c.textPrimary }, seen)
            assertEquals(4, seen.size)
        }
    }

    @Test
    fun mainColourRolesComeInPairs() {
        Themes.forEach { (dark, c) ->
            val s = readInTheme(dark) { MaterialTheme.colorScheme }

            assertEquals(
                "dark=$dark",
                listOf(
                    c.accent to c.onAccent,
                    c.accent to c.onAccent,
                    c.background to c.textPrimary,
                    c.surface to c.textPrimary,
                    c.track to c.textSecondary,
                    c.destructive to c.surface,
                    c.textMuted to c.hairline,
                ),
                listOf(
                    s.primary to s.onPrimary,
                    s.secondary to s.onSecondary,
                    s.background to s.onBackground,
                    s.surface to s.onSurface,
                    s.surfaceVariant to s.onSurfaceVariant,
                    s.error to s.onError,
                    s.outline to s.outlineVariant,
                ),
            )
        }
    }

    @Test
    fun textSlotsUseTheTypeScale() {
        val slots =
            readInTheme(dark = true) {
                with(MaterialTheme.typography) {
                    listOf(
                        listOf(displayLarge, displayMedium, displaySmall),
                        listOf(headlineLarge, headlineMedium, headlineSmall),
                        listOf(titleLarge, titleMedium, titleSmall),
                        listOf(bodyLarge, bodyMedium, bodySmall),
                        listOf(labelLarge, labelMedium, labelSmall),
                    )
                }
            }

        assertEquals(
            listOf(
                "30/600 30/600 30/600",
                "30/600 30/600 30/600",
                "18/600 18/600 15/500",
                "15/400 15/400 13/400",
                "15/500 13/400 11/400",
            ),
            slots.map { row -> row.joinToString(" ") { it.scale() } },
        )
    }

    // Radii in dp: top start, top end, bottom end, bottom start.
    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun componentShapesAreBarelyRounded() {
        val shapes =
            readInTheme(dark = true) {
                with(MaterialTheme.shapes) {
                    mapOf(
                        "extraSmall" to extraSmall,
                        "small" to small,
                        "medium" to medium,
                        "large" to large,
                        "largeIncreased" to largeIncreased,
                        "extraLarge" to extraLarge,
                        "extraLargeIncreased" to extraLargeIncreased,
                        "extraExtraLarge" to extraExtraLarge,
                    ) + dialogAndSheetShapes()
                }
            }

        assertEquals(
            mapOf(
                "extraSmall" to "6 6 6 6",
                "small" to "6 6 6 6",
                "medium" to "8 8 8 8",
                "large" to "8 8 8 8",
                "largeIncreased" to "8 8 8 8",
                "extraLarge" to "10 10 10 10",
                "extraLargeIncreased" to "10 10 10 10",
                "extraExtraLarge" to "10 10 10 10",
                "alertDialog" to "10 10 10 10",
                "modalBottomSheet" to "10 10 0 0",
            ),
            shapes.mapValues { it.value.radii() },
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun dialogAndSheetShapes(): Map<String, Shape> =
        mapOf("alertDialog" to AlertDialogDefaults.shape, "modalBottomSheet" to BottomSheetDefaults.ExpandedShape)

    private fun TextStyle.scale() = "${fontSize.value.toInt()}/${fontWeight?.weight}"
}

// At a density of 1, a pixel is a dp.
internal fun Shape.radii(): String {
    val shape = this as CornerBasedShape
    return listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart)
        .joinToString(" ") { it.toPx(Size(100f, 100f), Density(1f)).toInt().toString() }
}
