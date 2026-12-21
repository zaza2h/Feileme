package com.hitgum.feileme

import android.os.Bundle
import com.hitgum.feileme.ui.components.LocalHaptics
import com.hitgum.feileme.ui.components.rememberFeilemeHaptics
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import com.hitgum.feileme.feature.settings.*
import java.time.LocalDate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import com.hitgum.feileme.feature.lock.AppLock
import com.hitgum.feileme.feature.lock.LockGate
import com.hitgum.feileme.feature.lock.LockSession
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode
import com.hitgum.feileme.feature.home.DefaultFillHours
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.ui.theme.DisplaySettings
import com.hitgum.feileme.ui.theme.LocalDisplaySettings

private const val PreferencesName = "feileme_preferences"
private const val FillHoursKey = "water_fill_hours"
private const val PredictiveBackKey = "predictive_back"
private const val ThemeModeKey = "theme_mode"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PreferencesName, MODE_PRIVATE)
        enableEdgeToEdge()

        val session by viewModels<LockSession>()
        val lock = AppLock(this, preferences, session)
        lifecycle.addObserver(lock)
        // Restore any in-flight operation on recreation. A fresh launch needs no transfer model.
        val model by viewModels<RecordTransfer>()
        var activeTransfer by mutableStateOf(if (savedInstanceState != null) model else null)
        fun transfer() = model.also { activeTransfer = it }
        val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) transfer().preview(it)
        }
        val create = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            if (it != null) transfer().export(it)
        }
        val zhengqi = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) transfer().preview(it, fromZhengqi = true)
        }
        val actions = TransferActions(
            open = { open.launch(arrayOf("*/*")) },
            zhengqi = { zhengqi.launch(arrayOf("*/*")) },
            export = { transfer().requestExport() }
        )

        setContent {
            val haptics = rememberFeilemeHaptics(preferences)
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
            FeilemeTheme(darkTheme = dark, palette = palette, pureBlack = display.pureBlack) {
                LockGate(lock) {
                    CompositionLocalProvider(
                        LocalTransfer provides actions,
                        LocalHaptics provides haptics,
                        LocalDisplaySettings provides display
                    ) {
                        activeTransfer?.let { transfer ->
                            TransferDialog(transfer) {
                                create.launch("${getString(R.string.app_name)}-${LocalDate.now()}.csv")
                            }
                        }
                        FeilemeApp(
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
