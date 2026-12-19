package io.github.zaza2h.hitgum.ui.theme

import android.content.SharedPreferences
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec.SpecVersion
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

enum class PaletteStyle(val title: String) {
    TONAL_SPOT("Tonal Spot"), NEUTRAL("Neutral"), VIBRANT("Vibrant"), EXPRESSIVE("Expressive"),
    RAINBOW("Rainbow"), FRUIT_SALAD("FruitSalad"), MONOCHROME("Monochrome"), FIDELITY("Fidelity"), CONTENT("Content");

    // MaterialKolor 4.1.1 uses the 2021 specification for the other variants.
    val supports2025: Boolean
        get() = this == TONAL_SPOT || this == NEUTRAL || this == VIBRANT || this == EXPRESSIVE
}

enum class PaletteSpec(val title: String) {
    CLASSIC("Material 3 (2021)"), EXPRESSIVE("Expressive (2025)")
}

const val DaymarkSeed = 0x2955AD

// A null seed follows the system accent. Custom seeds store opaque RGB, without alpha.
data class PaletteSettings(
    val seed: Int? = null,
    val style: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val spec: PaletteSpec = PaletteSpec.EXPRESSIVE,
    val recent: List<Int> = emptyList()
) {
    val effectiveSpec: PaletteSpec
        get() = if (style.supports2025) spec else PaletteSpec.CLASSIC

    fun withSeed(rgb: Int?) = copy(
        seed = rgb,
        recent = (listOfNotNull(rgb, seed) + recent).distinct().take(5)
    )

    fun save(prefs: SharedPreferences) {
        prefs.edit().putInt("accent_rgb", seed ?: -1)
            .putString("recent_accents", recent.joinToString(","))
            .putString("palette_style", style.name)
            .putString("palette_spec", spec.name)
            .apply()
    }

    companion object {
        fun load(prefs: SharedPreferences): PaletteSettings {
            val fallback = if (prefs.getBoolean("dynamic_color", true)) -1 else DaymarkSeed
            return PaletteSettings(
                prefs.getInt("accent_rgb", fallback).takeIf { it in 0..0xFFFFFF },
                PaletteStyle.entries.find { it.name == prefs.getString("palette_style", null) } ?: PaletteStyle.TONAL_SPOT,
                PaletteSpec.entries.find { it.name == prefs.getString("palette_spec", null) } ?: PaletteSpec.EXPRESSIVE,
                prefs.getString("recent_accents", null).orEmpty().split(',')
                    .mapNotNull { it.toIntOrNull() }.filter { it in 0..0xFFFFFF }.distinct().take(5)
            )
        }
    }
}

internal fun PaletteSettings.generateScheme(systemAccent: Int, dark: Boolean): ColorScheme {
    val source = Hct.fromInt((seed ?: systemAccent) or 0xFF000000.toInt())
    val version = if (effectiveSpec == PaletteSpec.CLASSIC) SpecVersion.SPEC_2021 else SpecVersion.SPEC_2025
    val scheme = when (style) {
        PaletteStyle.TONAL_SPOT -> SchemeTonalSpot(source, dark, 0.0, version)
        PaletteStyle.NEUTRAL -> SchemeNeutral(source, dark, 0.0, version)
        PaletteStyle.VIBRANT -> SchemeVibrant(source, dark, 0.0, version)
        PaletteStyle.EXPRESSIVE -> SchemeExpressive(source, dark, 0.0, version)
        PaletteStyle.RAINBOW -> SchemeRainbow(source, dark, 0.0, version)
        PaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(source, dark, 0.0, version)
        PaletteStyle.MONOCHROME -> SchemeMonochrome(source, dark, 0.0, version)
        PaletteStyle.FIDELITY -> SchemeFidelity(source, dark, 0.0, version)
        PaletteStyle.CONTENT -> SchemeContent(source, dark, 0.0, version)
    }
    return lightColorScheme(
        primary = Color(scheme.primary),
        onPrimary = Color(scheme.onPrimary),
        primaryContainer = Color(scheme.primaryContainer),
        onPrimaryContainer = Color(scheme.onPrimaryContainer),
        inversePrimary = Color(scheme.inversePrimary),
        secondary = Color(scheme.secondary),
        onSecondary = Color(scheme.onSecondary),
        secondaryContainer = Color(scheme.secondaryContainer),
        onSecondaryContainer = Color(scheme.onSecondaryContainer),
        tertiary = Color(scheme.tertiary),
        onTertiary = Color(scheme.onTertiary),
        tertiaryContainer = Color(scheme.tertiaryContainer),
        onTertiaryContainer = Color(scheme.onTertiaryContainer),
        background = Color(scheme.background),
        onBackground = Color(scheme.onBackground),
        surface = Color(scheme.surface),
        onSurface = Color(scheme.onSurface),
        surfaceVariant = Color(scheme.surfaceVariant),
        onSurfaceVariant = Color(scheme.onSurfaceVariant),
        surfaceTint = Color(scheme.surfaceTint),
        inverseSurface = Color(scheme.inverseSurface),
        inverseOnSurface = Color(scheme.inverseOnSurface),
        error = Color(scheme.error),
        onError = Color(scheme.onError),
        errorContainer = Color(scheme.errorContainer),
        onErrorContainer = Color(scheme.onErrorContainer),
        outline = Color(scheme.outline),
        outlineVariant = Color(scheme.outlineVariant),
        scrim = Color(scheme.scrim),
        surfaceBright = Color(scheme.surfaceBright),
        surfaceDim = Color(scheme.surfaceDim),
        surfaceContainer = Color(scheme.surfaceContainer),
        surfaceContainerHigh = Color(scheme.surfaceContainerHigh),
        surfaceContainerHighest = Color(scheme.surfaceContainerHighest),
        surfaceContainerLow = Color(scheme.surfaceContainerLow),
        surfaceContainerLowest = Color(scheme.surfaceContainerLowest),
        primaryFixed = Color(scheme.primaryFixed),
        primaryFixedDim = Color(scheme.primaryFixedDim),
        onPrimaryFixed = Color(scheme.onPrimaryFixed),
        onPrimaryFixedVariant = Color(scheme.onPrimaryFixedVariant),
        secondaryFixed = Color(scheme.secondaryFixed),
        secondaryFixedDim = Color(scheme.secondaryFixedDim),
        onSecondaryFixed = Color(scheme.onSecondaryFixed),
        onSecondaryFixedVariant = Color(scheme.onSecondaryFixedVariant),
        tertiaryFixed = Color(scheme.tertiaryFixed),
        tertiaryFixedDim = Color(scheme.tertiaryFixedDim),
        onTertiaryFixed = Color(scheme.onTertiaryFixed),
        onTertiaryFixedVariant = Color(scheme.onTertiaryFixedVariant),
    )
}
