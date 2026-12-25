package com.hitgum.feileme.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import com.hitgum.feileme.MainScaffold
import com.hitgum.feileme.LaunchRequest
import androidx.compose.ui.Modifier
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.RecordEdit
import com.hitgum.feileme.feature.calendar.CalendarScreen
import com.hitgum.feileme.feature.home.HomeScreen
import com.hitgum.feileme.feature.home.gapHistory
import com.hitgum.feileme.feature.calendar.dailyCounts
import com.hitgum.feileme.feature.statistics.Statistics
import com.hitgum.feileme.feature.settings.AboutScreen
import com.hitgum.feileme.feature.settings.DataManagementScreen
import com.hitgum.feileme.feature.settings.ChangelogScreen
import com.hitgum.feileme.feature.settings.SettingsScreen
import com.hitgum.feileme.feature.statistics.StatisticsScreen
import java.time.Instant
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.feature.timer.*

private const val SlideDurationMillis = 240

@Composable
internal fun FeilemeNavHost(
    store: RecordStore,
    launchRequest: LaunchRequest?,
    consumeLaunchRequest: () -> Unit,
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    selectedTab: FeilemeTopLevelDestination,
    onTabSelected: (FeilemeTopLevelDestination) -> Unit,
    records: List<FeilemeRecord>,
    recordsAvailable: Boolean,
    saving: Boolean,
    onRecordRequest: (RecordEdit) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    palette: PaletteSettings,
    onPaletteChange: (PaletteSettings) -> Unit
) {
    val timer by store.stopwatch.collectAsState()
    val recordEnabled = recordsAvailable && !saving
    val homeRecords = remember(records) { records.filter { it.type == RecordType.MASTURBATION } }
    var current by rememberSaveable { mutableStateOf(FeilemeRoutes.Main) }
    val previous = when (current) {
        FeilemeRoutes.TimerHistory -> FeilemeRoutes.Timer
        FeilemeRoutes.Main -> null
        FeilemeRoutes.Changelog -> FeilemeRoutes.About
        else -> FeilemeRoutes.Main
    }
    val pages = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    var navigating by remember { mutableStateOf(false) }

    suspend fun pop(previewed: Boolean) {
        if (previous == null || navigating) return
        navigating = true
        try {
            if (!previewed) offset.animateTo(1f, tween(SlideDurationMillis))
            pages.removeState(current)
            current = previous
            offset.snapTo(0f)
        } finally {
            navigating = false
        }
    }
    val back = rememberPageSlide(previous != null, predictiveBack && !navigating) { pop(it) }
    val showPrevious by remember { derivedStateOf { back.value > 0f || offset.value > 0f } }

    fun open(target: String) {
        if (navigating || back.value > 0f) return
        navigating = true
        scope.launch {
            try {
                offset.snapTo(1f)
                current = target
                offset.animateTo(0f, tween(SlideDurationMillis))
            } finally {
                navigating = false
            }
        }
    }

    fun recordNow() {
        onRecordRequest(RecordEdit(RecordType.MASTURBATION, Instant.now(), java.time.ZoneId.systemDefault(), 1))
    }

    LaunchedEffect(launchRequest, navigating, recordEnabled) {
        if (launchRequest == null || navigating) return@LaunchedEffect
        if (launchRequest == LaunchRequest.QuickRecord && !recordEnabled) return@LaunchedEffect
        consumeLaunchRequest()
        current = if (launchRequest == LaunchRequest.Timer) FeilemeRoutes.Timer else FeilemeRoutes.Main
        when (launchRequest) {
            LaunchRequest.Timer -> Unit
            LaunchRequest.Calendar -> onTabSelected(FeilemeTopLevelDestination.Calendar)
            LaunchRequest.Statistics -> onTabSelected(FeilemeTopLevelDestination.Statistics)
            LaunchRequest.QuickRecord -> {
                onTabSelected(FeilemeTopLevelDestination.Home)
                recordNow()
            }
        }
    }

    @Composable
    fun Page(route: String) {
        val onBack: () -> Unit = {
            if (route == current && back.value == 0f) scope.launch { pop(false) }
        }
        when (route) {
            FeilemeRoutes.Main -> {
                val currentTime = pageTime(selectedTab, homeRecords)
                // Capture immutable inputs, not the changing navigation states, for background work.
                val snapshot = records
                val home = homeRecords
                val zone = currentTime.zone
                val today = currentTime.toLocalDate()
                val history = remember(home, zone) { lazy { gapHistory(home, zone) } }
                val days = remember(snapshot, zone) { lazy { dailyCounts(snapshot, zone) } }
                val statistics = remember(snapshot, today, zone) { lazy { Statistics(snapshot, today, zone) } }
                MainScaffold(selectedTab, onTabSelected) {
                    MainPages(
                        selectedTab, predictiveBack, active = route == current,
                        onHome = { onTabSelected(FeilemeTopLevelDestination.Home) }
                    ) { destination ->
                        when (destination) {
                            FeilemeTopLevelDestination.Home -> HomeScreen(
                                selected = selectedTab == FeilemeTopLevelDestination.Home,
                                predictiveBack = predictiveBack,
                                fillHours = fillHours,
                                records = home, cachedHistory = history,
                                now = currentTime,
                                timerAction = {
                                    TimerShortcut(timer) { if (route == current) open(FeilemeRoutes.Timer) }
                                },
                                recordEnabled = recordsAvailable,
                                saving = saving,
                                onRecord = ::recordNow
                            )
                            FeilemeTopLevelDestination.Calendar -> CalendarScreen(
                                predictiveBack = predictiveBack,
                                records = snapshot, today = today, zone = zone, cachedDays = days,
                                recordEnabled = recordEnabled, onRecord = onRecordRequest
                            )
                            FeilemeTopLevelDestination.Statistics -> StatisticsScreen(
                                records = snapshot, today = today, zone = zone,
                                cachedStats = statistics
                            )
                            FeilemeTopLevelDestination.Settings -> SettingsScreen(
                                predictiveBack = predictiveBack,
                                onPredictiveBackChange = onPredictiveBackChange,
                                fillHours = fillHours,
                                onFillHoursChange = onFillHoursChange,
                                onOpenData = { if (route == current) open(FeilemeRoutes.DataManagement) },
                                onOpenAbout = { if (route == current) open(FeilemeRoutes.About) },
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                palette = palette,
                                onPaletteChange = onPaletteChange
                            )
                        }
                    }
                }
            }
            FeilemeRoutes.Timer -> TimerScreen(
                timer, homeRecords, store, recordEnabled, detailInsets(), onBack,
                onHistory = { if (route == current) open(FeilemeRoutes.TimerHistory) }
            )
            FeilemeRoutes.TimerHistory -> TimerHistory(homeRecords, detailInsets(), onBack)
            FeilemeRoutes.DataManagement -> DataManagementScreen(
                enabled = recordEnabled, onBack = onBack, modifier = detailInsets()
            )
            FeilemeRoutes.About -> AboutScreen(
                modifier = detailInsets(), onBack = onBack,
                onOpenChangelog = { if (route == current) open(FeilemeRoutes.Changelog) }
            )
            FeilemeRoutes.Changelog -> ChangelogScreen(
                onBack = onBack, modifier = detailInsets(WindowInsetsSides.Horizontal)
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Keep the preview's composition when it becomes the foreground page.
        val routes = if (showPrevious && previous != null) listOf(previous, current) else listOf(current)
        for (route in routes) key(route) {
            val foreground = route == current
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = if (foreground) direction * size.width * (offset.value + back.value) else 0f
            }) {
                pages.SaveableStateProvider(route) { Page(route) }
            }
        }
        // Don't let a second touch activate a partially exposed settings row.
        if (showPrevious) Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
    }
}

@Composable
private fun detailInsets(
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
) = Modifier
    .background(MaterialTheme.colorScheme.surface)
    .windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
