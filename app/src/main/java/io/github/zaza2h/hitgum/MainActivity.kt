package io.github.zaza2h.hitgum

import android.os.Bundle
import io.github.zaza2h.hitgum.ui.components.LocalHaptics
import io.github.zaza2h.hitgum.ui.components.rememberDaymarkHaptics
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import io.github.zaza2h.hitgum.feature.settings.*
import java.time.LocalDate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import io.github.zaza2h.hitgum.feature.lock.AppLock
import io.github.zaza2h.hitgum.feature.lock.LockGate
import io.github.zaza2h.hitgum.feature.lock.LockSession
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.zaza2h.hitgum.ui.theme.PaletteSettings
import io.github.zaza2h.hitgum.ui.theme.ThemeMode
import io.github.zaza2h.hitgum.feature.home.DefaultFillHours
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import io.github.zaza2h.hitgum.ui.theme.DisplaySettings
import io.github.zaza2h.hitgum.ui.theme.LocalDisplaySettings

private const val PreferencesName = "daymark_preferences"
private const val FillHoursKey = "water_fill_hours"
private const val PredictiveBackKey = "predictive_back"
private const val ThemeModeKey = "theme_mode"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences(PreferencesName, MODE_PRIVATE)

        val session by viewModels<LockSession>()
        val lock = AppLock(this, preferences, session)
        lifecycle.addObserver(lock)
        val transfer by viewModels<RecordTransfer>()
        val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) transfer.preview(it)
        }
        val create = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            if (it != null) transfer.export(it)
        }
        val zhengqi = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) transfer.preview(it, fromZhengqi = true)
        }
        val actions = TransferActions(
            open = { open.launch(arrayOf("*/*")) },
            zhengqi = { zhengqi.launch(arrayOf("*/*")) },
            export = { transfer.requestExport() }
        )

        setContent {
            val haptics = rememberDaymarkHaptics(preferences)
            var predictiveBack by remember {
                mutableStateOf(preferences.getBoolean(PredictiveBackKey, true))
            }
            var palette by remember { mutableStateOf(PaletteSettings.load(preferences)) }

            var fillHours by remember {
                mutableIntStateOf(preferences.getInt(FillHoursKey, DefaultFillHours).coerceAtLeast(1))
            }

            var themeMode by remember {
                mutableStateOf(ThemeMode.fromKey(preferences.getString(ThemeModeKey, null)))
            }
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }

            val display = remember { DisplaySettings(preferences) }
            DaymarkTheme(darkTheme = dark, palette = palette, pureBlack = display.pureBlack) {
                LockGate(lock) {
                    CompositionLocalProvider(
                        LocalTransfer provides actions,
                        LocalHaptics provides haptics,
                        LocalDisplaySettings provides display
                    ) {
                        TransferDialog(transfer) { create.launch("Daymark-${LocalDate.now()}.csv") }
                        DaymarkApp(
                            fillHours = fillHours,
                            onFillHoursChange = { hours ->
                                fillHours = hours
                                preferences.edit().putInt(FillHoursKey, hours).apply()
                            },
                            themeMode = themeMode,
                            onThemeModeChange = { mode ->
                                themeMode = mode
                                preferences.edit().putString(ThemeModeKey, mode.key).apply()
                            },
                            predictiveBack = predictiveBack,
                            onPredictiveBackChange = {
                                predictiveBack = it
                                preferences.edit().putBoolean(PredictiveBackKey, it).apply()
                            },
                            palette = palette,
                            onPaletteChange = {
                                palette = it
                                it.save(preferences)
                            }
                        )
                    }
                }
            }
        }
    }
}
