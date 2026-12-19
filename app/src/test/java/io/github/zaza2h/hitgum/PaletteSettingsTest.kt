package io.github.zaza2h.hitgum

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.zaza2h.hitgum.ui.theme.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteSettingsTest {
    @Test
    fun recentAccentsKeepFiveUniqueColorsAcrossSystemSwitches() {
        val palette = (1..6).fold(PaletteSettings()) { state, rgb -> state.withSeed(rgb) }
        assertEquals(listOf(6, 5, 4, 3, 2), palette.recent)
        assertEquals(listOf(4, 6, 5, 3, 2), palette.withSeed(4).withSeed(null).recent)
    }

    @Test
    fun paletteStylesAndSpecsProduceDistinctReadableSchemes() {
        for (dark in listOf(false, true)) {
            val signatures = mutableMapOf<Pair<PaletteStyle, PaletteSpec>, List<Color>>()
            for (style in PaletteStyle.entries) for (spec in PaletteSpec.entries) {
                val settings = PaletteSettings(DaymarkSeed, style, spec)
                val colors = settings.generateScheme(0, dark)
                val key = style to settings.effectiveSpec
                val signature = listOf(colors.primary, colors.secondary, colors.tertiary, colors.surface)
                assertEquals(signature, signatures.getOrPut(key) { signature })
                for ((text, background) in listOf(
                    colors.onSurface to colors.surface,
                    colors.onSurfaceVariant to colors.surfaceContainer,
                    colors.onPrimary to colors.primary,
                    colors.onPrimaryContainer to colors.primaryContainer
                )) {
                    val a = text.luminance() + .05f
                    val b = background.luminance() + .05f
                    assertTrue("$style $spec dark=$dark $text on $background", maxOf(a,b) / minOf(a,b) >= 4.5f)
                }
            }
            assertEquals(13, signatures.size)
            assertEquals(signatures.size, signatures.values.toSet().size)
        }
    }
}
