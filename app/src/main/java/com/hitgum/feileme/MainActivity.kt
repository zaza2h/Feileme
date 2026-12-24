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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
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
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.data.userPreferences
import com.hitgum.feileme.data.configureBackup
import com.hitgum.feileme.data.plan

private const val FillHoursKey = "water_fill_hours"
private const val PredictiveBackKey = "predictive_back"
private const val ThemeModeKey = "theme_mode"

class MainActivity : ComponentActivity() {
    override fun onDestroy() {
        // A new task must not replay a previous task's feedback.
        if (isFinishing) RecordStore.get(this).controller.dismissFeedback()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = userPreferences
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
        val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
            if (it != null) transfer().backup(it)
        }
        val restoreBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) transfer().inspect(it)
        }
        var showAutoBackup by mutableStateOf(false)
        fun schedule(uri: android.net.Uri?, keep: Int) {
            try {
                configureBackup(uri, keep)
                android.widget.Toast.makeText(this, if (uri == null) "已关闭定期备份" else "已启用每日备份",
                    android.widget.Toast.LENGTH_SHORT).show()
                showAutoBackup = false
            } catch (_: Exception) {
                android.widget.Toast.makeText(this, "无法启用，请选择可读写的目录",
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }
        val folder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
            if (it != null) schedule(it, plan.getInt("pendingKeep", 7))
        }
        val actions = TransferActions(
            backup = { saveBackup.launch("飞了么-${LocalDate.now()}.flm") },
            restore = { restoreBackup.launch(arrayOf("*/*")) },
            autoBackup = { showAutoBackup = true },
            open = { open.launch(arrayOf("*/*")) },
            zhengqi = { zhengqi.launch(arrayOf("*/*")) },
            export = { transfer().requestExport() }
        )

        val store = RecordStore.get(this)
        val initialRevision = store.settingsRevision.value
        setContent {
            val revision by store.settingsRevision.collectAsState()
            // Apply restored preferences after the result dialog closes, preserving its window.
            val transferOpen = activeTransfer?.state != null
            LaunchedEffect(revision, transferOpen) {
                if (revision != initialRevision && !transferOpen) recreate()
            }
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
                        if (showAutoBackup) AutoBackupDialog(
                            choose = { keep ->
                                plan.edit().putInt("pendingKeep", keep).apply()
                                folder.launch(null)
                            },
                            update = ::schedule,
                            close = { showAutoBackup = false }
                        )
                        activeTransfer?.let { transfer ->
                            TransferDialog(transfer) {
                                create.launch("${getString(R.string.app_name)}-${LocalDate.now()}.csv")
                            }
                        }
                        FeilemeApp(
                            store = store,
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
