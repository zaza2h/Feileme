package io.github.zaza2h.hitgum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.zaza2h.hitgum.feature.home.DefaultFillHours
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

private const val PreferencesName = "daymark_preferences"
private const val FillHoursKey = "water_fill_hours"
private const val DynamicColorKey = "dynamic_color"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences(PreferencesName, MODE_PRIVATE)
        val initialDynamicColor = preferences.getBoolean(DynamicColorKey, true)

        setContent {
            var dynamicColor by remember { mutableStateOf(initialDynamicColor) }

            var fillHours by remember {
                mutableIntStateOf(preferences.getInt(FillHoursKey, DefaultFillHours).coerceAtLeast(1))
            }

            DaymarkTheme(dynamicColor = dynamicColor) {
                DaymarkApp(
                    fillHours = fillHours,
                    onFillHoursChange = { hours ->
                        fillHours = hours
                        preferences.edit().putInt(FillHoursKey, hours).apply()
                    },
                    dynamicColor = dynamicColor,
                    onDynamicColorChange = { enabled ->
                        dynamicColor = enabled
                        preferences.edit()
                            .putBoolean(DynamicColorKey, enabled)
                            .apply()
                    }
                )
            }
        }
    }
}
