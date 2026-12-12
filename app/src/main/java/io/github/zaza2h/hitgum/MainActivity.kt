package io.github.zaza2h.hitgum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

private const val PreferencesName = "daymark_preferences"
private const val DynamicColorKey = "dynamic_color"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences(PreferencesName, MODE_PRIVATE)
        val initialDynamicColor = preferences.getBoolean(DynamicColorKey, true)

        setContent {
            var dynamicColor by remember { mutableStateOf(initialDynamicColor) }

            DaymarkTheme(dynamicColor = dynamicColor) {
                DaymarkApp(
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
