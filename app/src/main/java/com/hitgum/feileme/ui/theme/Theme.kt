package com.hitgum.feileme.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme by lazy {
    darkColorScheme(
        primary = FeilemeDarkPrimary,
        onPrimary = FeilemeDarkOnPrimary,
        primaryContainer = FeilemeDarkPrimaryContainer,
        onPrimaryContainer = FeilemeDarkOnPrimaryContainer,
        secondary = FeilemeDarkSecondary,
        secondaryContainer = FeilemeDarkSecondaryContainer,
        onSecondaryContainer = FeilemeDarkInk,
        tertiary = FeilemeDarkTertiary,
        tertiaryContainer = FeilemeDarkTertiaryContainer,
        background = FeilemeDarkBackground,
        onBackground = FeilemeDarkInk,
        surface = FeilemeDarkSurface,
        surfaceContainerLow = FeilemeDarkSurfaceVariant,
        surfaceContainer = FeilemeDarkNavigationSurface,
        onSurface = FeilemeDarkInk,
        surfaceVariant = FeilemeDarkSurfaceVariant,
        onSurfaceVariant = FeilemeDarkMuted,
        outline = FeilemeDarkOutline
    )
}

private val LightColorScheme by lazy {
    lightColorScheme(
        primary = FeilemeLightPrimary,
        onPrimary = FeilemeLightOnPrimary,
        primaryContainer = FeilemeLightPrimaryContainer,
        onPrimaryContainer = FeilemeLightOnPrimaryContainer,
        secondary = FeilemeLightSecondary,
        secondaryContainer = FeilemeLightSecondaryContainer,
        onSecondaryContainer = FeilemeLightInk,
        tertiary = FeilemeLightTertiary,
        tertiaryContainer = FeilemeLightTertiaryContainer,
        background = FeilemeLightBackground,
        onBackground = FeilemeLightInk,
        surface = FeilemeLightBackground,
        surfaceContainerLow = FeilemeLightQuietSurface,
        surfaceContainer = FeilemeLightNavigationSurface,
        onSurface = FeilemeLightInk,
        surfaceVariant = FeilemeLightSurfaceVariant,
        onSurfaceVariant = FeilemeLightMuted,
        outline = FeilemeLightOutline
    )
}

@Composable
fun FeilemeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    palette: PaletteSettings? = null,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        palette != null -> {
            val accent = colorResource(android.R.color.system_accent1_500).toArgb()
            remember(palette, accent, darkTheme) { palette.generateScheme(accent, darkTheme) }
        }
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = if (darkTheme && pureBlack) colorScheme.withBlackBackground() else colorScheme,
        content = content
    )
}

private fun ColorScheme.withBlackBackground(): ColorScheme {
    fun tinted(gray: Long) = lerp(Color(gray), primary, .035f)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = tinted(0xFF080808),
        surfaceContainerLow = tinted(0xFF101010),
        surfaceContainer = tinted(0xFF141414),
        surfaceContainerHigh = tinted(0xFF1C1C1C),
        surfaceContainerHighest = tinted(0xFF292929)
    )
}
