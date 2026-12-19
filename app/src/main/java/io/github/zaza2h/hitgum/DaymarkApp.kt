package io.github.zaza2h.hitgum

import android.database.SQLException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.compose.rememberNavController
import io.github.zaza2h.hitgum.ui.theme.PaletteSettings
import io.github.zaza2h.hitgum.ui.theme.ThemeMode
import io.github.zaza2h.hitgum.data.RecordStore
import io.github.zaza2h.hitgum.navigation.DaymarkNavHost
import io.github.zaza2h.hitgum.navigation.DaymarkTopLevelDestination
import io.github.zaza2h.hitgum.ui.components.MediumWindowWidthDp
import io.github.zaza2h.hitgum.ui.components.LocalHaptics
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MediumWindowHeightDp = 480

@Composable
fun DaymarkApp(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    palette: PaletteSettings,
    onPaletteChange: (PaletteSettings) -> Unit
) {
    val navController = rememberNavController()
    var selectedTab by rememberSaveable { mutableStateOf(DaymarkTopLevelDestination.Home) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val store = remember(context) { RecordStore.get(context) }
    val records by store.records.collectAsState()
    var saving by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val recordSaved = stringResource(R.string.record_saved)
    val undo = stringResource(R.string.record_undo)
    val loadFailed = stringResource(R.string.record_load_failed)
    val saveFailed = stringResource(R.string.record_save_failed)
    val undoFailed = stringResource(R.string.record_undo_failed)

    LaunchedEffect(store) {
        try {
            store.load()
        } catch (_: SQLException) {
            snackbar.showSnackbar(loadFailed)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = ZonedDateTime.now()
        }
    }

    DaymarkNavHost(
        fillHours = fillHours,
        onFillHoursChange = onFillHoursChange,
        navController = navController,
        selectedTab = selectedTab,
        onTabSelected = { selectedTab = it },
        records = records.orEmpty(),
        now = now,
        recordEnabled = records != null && !saving,
        snackbar = snackbar,
        onRecordRequest = { edit ->
            if (!saving && edit.time <= Instant.now()) {
                saving = true
                scope.launch {
                    val record = try {
                        store.edit(edit)
                    } catch (_: SQLException) {
                        null
                    } finally {
                        saving = false
                    }
                    snackbar.currentSnackbarData?.dismiss()
                    if (record == null) {
                        haptics.failure()
                        snackbar.showSnackbar(saveFailed)
                        return@launch
                    }
                    haptics.record()
                    now = ZonedDateTime.now()
                    val result = snackbar.showSnackbar(
                        message = recordSaved,
                        actionLabel = undo,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        try {
                            store.undo(record)
                        } catch (_: SQLException) {
                            haptics.failure()
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(undoFailed)
                        }
                    }
                }
            }
        },
        themeMode = themeMode,
        onThemeModeChange = onThemeModeChange,
        predictiveBack = predictiveBack,
        onPredictiveBackChange = onPredictiveBackChange,
        palette = palette,
        onPaletteChange = onPaletteChange
    )
}

// The navigation chrome belongs to the main destination, so it remains in
// place beneath sliding detail pages and during cancelled back gestures.
@Composable
internal fun MainScaffold(
    selectedTab: DaymarkTopLevelDestination,
    onTabSelected: (DaymarkTopLevelDestination) -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val useRail = configuration.screenWidthDp >= MediumWindowWidthDp &&
        configuration.screenHeightDp >= MediumWindowHeightDp

    Row(Modifier.fillMaxSize()) {
        if (useRail) {
            WideNavigationRail(
                modifier = Modifier.fillMaxHeight(),
                arrangement = Arrangement.Center
            ) {
                DaymarkTopLevelDestination.entries.forEach { destination ->
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = destination == selectedTab,
                        onClick = { onTabSelected(destination) },
                        icon = { DestinationIcon(destination, selectedTab == destination) },
                        label = { Text(stringResource(destination.labelRes)) }
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                (if (useRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal) +
                    WindowInsetsSides.Bottom
            ),
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    val colors = MaterialTheme.colorScheme
                    val width = Modifier.widthIn(max = 240.dp)
                    val shape = MaterialTheme.shapes.extraLarge
                    if (data.visuals.actionLabel == null && !data.visuals.withDismissAction) {
                        Snackbar(
                            modifier = width.padding(12.dp),
                            shape = shape,
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.onSurface
                        ) {
                            Text(data.visuals.message, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    } else {
                        Snackbar(
                            snackbarData = data,
                            modifier = width,
                            shape = shape,
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.onSurface,
                            actionColor = colors.primary
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    val surface = MaterialTheme.colorScheme.surface
                    ShortNavigationBar(
                        containerColor = if (surface == Color.Black) surface else ShortNavigationBarDefaults.containerColor
                    ) {
                        DaymarkTopLevelDestination.entries.forEach { destination ->
                            ShortNavigationBarItem(
                                selected = destination == selectedTab,
                                onClick = { onTabSelected(destination) },
                                icon = { DestinationIcon(destination, selectedTab == destination) },
                                label = { Text(stringResource(destination.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                content()
            }
        }
    }
}

@Composable
private fun DestinationIcon(destination: DaymarkTopLevelDestination, selected: Boolean) {
    Icon(
        imageVector = if (selected) destination.selectedIcon else destination.icon,
        contentDescription = null
    )
}
