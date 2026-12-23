package com.hitgum.feileme.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import com.hitgum.feileme.MainScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.RecordEdit
import androidx.compose.runtime.remember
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

private const val SlideDurationMillis = 240

// The outgoing screen can still receive taps while the new screen slides in.
private fun NavHostController.navigateFrom(source: NavBackStackEntry, route: String) {
    if (currentBackStackEntry === source) navigate(route) { launchSingleTop = true }
}

private fun NavHostController.backFrom(source: NavBackStackEntry) {
    if (currentBackStackEntry === source) navigateUp()
}

@Composable
internal fun FeilemeNavHost(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    navController: NavHostController,
    selectedTab: FeilemeTopLevelDestination,
    onTabSelected: (FeilemeTopLevelDestination) -> Unit,
    records: List<FeilemeRecord>,
    recordEnabled: Boolean,
    snackbar: SnackbarHostState,
    onRecordRequest: (RecordEdit) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    palette: PaletteSettings,
    onPaletteChange: (PaletteSettings) -> Unit
) {
    val tab by rememberUpdatedState(selectedTab)
    val selectTab by rememberUpdatedState(onTabSelected)
    val currentFillHours by rememberUpdatedState(fillHours)
    val changeFillHours by rememberUpdatedState(onFillHoursChange)
    val currentThemeMode by rememberUpdatedState(themeMode)
    val changeThemeMode by rememberUpdatedState(onThemeModeChange)
    val previewEnabled by rememberUpdatedState(predictiveBack)
    val changePreview by rememberUpdatedState(onPredictiveBackChange)
    val currentPalette by rememberUpdatedState(palette)
    val record by rememberUpdatedState(onRecordRequest)
    val changeColors by rememberUpdatedState(onPaletteChange)
    val currentRecords by rememberUpdatedState(records)
    val homeRecords by rememberUpdatedState(remember(records) {
        records.filter { it.type == RecordType.MASTURBATION }
    })
    val canRecord by rememberUpdatedState(recordEnabled)

    NavHost(
        navController = navController,
        startDestination = FeilemeRoutes.Main,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { slideIntoContainer(SlideDirection.Start, tween(SlideDurationMillis)) },
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = {
            slideOutOfContainer(SlideDirection.End, tween(SlideDurationMillis, easing = BackSlideEasing))
        }
    ) {
        composable(FeilemeRoutes.Main) { entry ->
            val currentTime = pageTime(tab, homeRecords)
            // Capture immutable inputs, not the changing navigation states, for background work.
            val snapshot = currentRecords
            val home = homeRecords
            val zone = currentTime.zone
            val today = currentTime.toLocalDate()
            val history = remember(home, zone) { lazy { gapHistory(home, zone) } }
            val days = remember(snapshot, zone) { lazy { dailyCounts(snapshot, zone) } }
            val statistics = remember(snapshot, today, zone) { lazy { Statistics(snapshot, today, zone) } }
            MainScaffold(tab, selectTab, snackbar) {
                MainPages(tab, previewEnabled, onHome = { selectTab(FeilemeTopLevelDestination.Home) }) { destination ->
                    when (destination) {
                        FeilemeTopLevelDestination.Home -> HomeScreen(
                            selected = tab == FeilemeTopLevelDestination.Home,
                            predictiveBack = previewEnabled,
                            fillHours = currentFillHours,
                            records = home, cachedHistory = history,
                            now = currentTime,
                            recordEnabled = canRecord,
                            onRecord = { record(RecordEdit(RecordType.MASTURBATION, Instant.now(), java.time.ZoneId.systemDefault(), 1)) }
                        )
                        FeilemeTopLevelDestination.Calendar -> CalendarScreen(
                            predictiveBack = previewEnabled,
                            records = snapshot, today = today, zone = zone, cachedDays = days,
                            recordEnabled = canRecord, onRecord = record
                        )
                        FeilemeTopLevelDestination.Statistics -> StatisticsScreen(
                            records = snapshot, today = today, zone = zone,
                            cachedStats = statistics, snackbar = snackbar
                        )
                        FeilemeTopLevelDestination.Settings -> SettingsScreen(
                            predictiveBack = previewEnabled,
                            onPredictiveBackChange = { changePreview(it) },
                            fillHours = currentFillHours,
                            onFillHoursChange = { changeFillHours(it) },
                            onOpenData = { navController.navigateFrom(entry, FeilemeRoutes.DataManagement) },
                            onOpenAbout = { navController.navigateFrom(entry, FeilemeRoutes.About) },
                            themeMode = currentThemeMode,
                            onThemeModeChange = { changeThemeMode(it) },
                            palette = currentPalette,
                            onPaletteChange = { changeColors(it) }
                        )
                    }
                }
            }
        }
        composable(FeilemeRoutes.DataManagement) { entry ->
            DataManagementScreen(enabled = canRecord, onBack = { navController.backFrom(entry) }, modifier = detailInsets())
        }
        composable(FeilemeRoutes.About) { entry ->
            PlainBackWhenDisabled(previewEnabled, navController)
            AboutScreen(
                modifier = detailInsets(),
                onBack = { navController.backFrom(entry) },
                onOpenChangelog = { navController.navigateFrom(entry, FeilemeRoutes.Changelog) }
            )
        }
        composable(FeilemeRoutes.Changelog) { entry ->
            PlainBackWhenDisabled(previewEnabled, navController)
            ChangelogScreen(onBack = { navController.backFrom(entry) }, modifier = detailInsets())
        }
    }
}

@Composable
private fun detailInsets() = Modifier
    .background(MaterialTheme.colorScheme.surface)
    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))

// Register inside each destination, before its own handlers. NavHost otherwise
// starts seeking the previous entry as soon as it receives gesture progress.
@Composable
private fun PlainBackWhenDisabled(enabled: Boolean, controller: NavHostController) {
    BackHandler(enabled = !enabled) { controller.popBackStack() }
}
