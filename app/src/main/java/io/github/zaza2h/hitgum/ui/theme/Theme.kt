package io.github.zaza2h.hitgum.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = DaymarkDarkPrimary,
    onPrimary = DaymarkDarkOnPrimary,
    primaryContainer = DaymarkDarkPrimaryContainer,
    onPrimaryContainer = DaymarkDarkOnPrimaryContainer,
    secondary = DaymarkDarkSecondary,
    secondaryContainer = DaymarkDarkSecondaryContainer,
    onSecondaryContainer = DaymarkDarkInk,
    tertiary = DaymarkDarkTertiary,
    tertiaryContainer = DaymarkDarkTertiaryContainer,
    background = DaymarkDarkBackground,
    onBackground = DaymarkDarkInk,
    surface = DaymarkDarkSurface,
    surfaceContainerLow = DaymarkDarkSurfaceVariant,
    surfaceContainer = DaymarkDarkNavigationSurface,
    onSurface = DaymarkDarkInk,
    surfaceVariant = DaymarkDarkSurfaceVariant,
    onSurfaceVariant = DaymarkDarkMuted,
    outline = DaymarkDarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = DaymarkLightPrimary,
    onPrimary = DaymarkLightOnPrimary,
    primaryContainer = DaymarkLightPrimaryContainer,
    onPrimaryContainer = DaymarkLightOnPrimaryContainer,
    secondary = DaymarkLightSecondary,
    secondaryContainer = DaymarkLightSecondaryContainer,
    onSecondaryContainer = DaymarkLightInk,
    tertiary = DaymarkLightTertiary,
    tertiaryContainer = DaymarkLightTertiaryContainer,
    background = DaymarkLightBackground,
    onBackground = DaymarkLightInk,
    surface = DaymarkLightBackground,
    surfaceContainerLow = DaymarkLightQuietSurface,
    surfaceContainer = DaymarkLightNavigationSurface,
    onSurface = DaymarkLightInk,
    surfaceVariant = DaymarkLightSurfaceVariant,
    onSurfaceVariant = DaymarkLightMuted,
    outline = DaymarkLightOutline
)

@Composable
fun DaymarkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
