package io.github.zaza2h.hitgum.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import io.github.zaza2h.hitgum.MainScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import io.github.zaza2h.hitgum.ui.theme.PaletteSettings
import io.github.zaza2h.hitgum.ui.theme.ThemeMode
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordType
import io.github.zaza2h.hitgum.data.RecordEdit
import androidx.compose.runtime.remember
import io.github.zaza2h.hitgum.feature.calendar.CalendarScreen
import io.github.zaza2h.hitgum.feature.home.HomeScreen
import io.github.zaza2h.hitgum.feature.settings.AboutScreen
import io.github.zaza2h.hitgum.feature.settings.ChangelogScreen
import io.github.zaza2h.hitgum.feature.settings.SettingsScreen
import io.github.zaza2h.hitgum.feature.statistics.StatisticsScreen
import java.time.Instant
import java.time.ZonedDateTime

private const val SlideDurationMillis = 240

@Composable
internal fun DaymarkNavHost(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    navController: NavHostController,
    selectedTab: DaymarkTopLevelDestination,
    onTabSelected: (DaymarkTopLevelDestination) -> Unit,
    records: List<DaymarkRecord>,
    now: ZonedDateTime,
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
    val currentTime by rememberUpdatedState(now)
    val canRecord by rememberUpdatedState(recordEnabled)

    NavHost(
        navController = navController,
        startDestination = DaymarkRoutes.Main,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { slideIntoContainer(SlideDirection.Start, tween(SlideDurationMillis)) },
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = {
            slideOutOfContainer(SlideDirection.End, tween(SlideDurationMillis, easing = BackSlideEasing))
        }
    ) {
        composable(DaymarkRoutes.Main) {
            MainScaffold(tab, selectTab, snackbar) {
                MainPages(tab, previewEnabled, onHome = { selectTab(DaymarkTopLevelDestination.Home) }) { destination ->
                    when (destination) {
                        DaymarkTopLevelDestination.Home -> HomeScreen(
                            predictiveBack = previewEnabled,
                            fillHours = currentFillHours,
                            records = homeRecords,
                            now = currentTime,
                            recordEnabled = canRecord,
                            onRecord = { record(RecordEdit(RecordType.MASTURBATION, Instant.now(), currentTime.zone, 1)) }
                        )
                        DaymarkTopLevelDestination.Calendar -> CalendarScreen(
                            predictiveBack = previewEnabled,
                            records = currentRecords, today = currentTime.toLocalDate(), zone = currentTime.zone,
                            recordEnabled = canRecord, onRecord = record
                        )
                        DaymarkTopLevelDestination.Statistics -> StatisticsScreen(
                            records = currentRecords, today = currentTime.toLocalDate(),
                            zone = currentTime.zone, snackbar = snackbar
                        )
                        DaymarkTopLevelDestination.Settings -> SettingsScreen(
                            predictiveBack = previewEnabled,
                            onPredictiveBackChange = { changePreview(it) },
                            fillHours = currentFillHours,
                            onFillHoursChange = { changeFillHours(it) },
                            onOpenAbout = { navController.navigate(DaymarkRoutes.About) },
                            themeMode = currentThemeMode,
                            onThemeModeChange = { changeThemeMode(it) },
                            palette = currentPalette,
                            onPaletteChange = { changeColors(it) }
                        )
                    }
                }
            }
        }
        composable(DaymarkRoutes.About) {
            PlainBackWhenDisabled(previewEnabled, navController)
            AboutScreen(
                modifier = detailInsets(),
                onBack = navController::navigateUp,
                onOpenChangelog = { navController.navigate(DaymarkRoutes.Changelog) }
            )
        }
        composable(DaymarkRoutes.Changelog) {
            PlainBackWhenDisabled(previewEnabled, navController)
            ChangelogScreen(onBack = navController::navigateUp, modifier = detailInsets())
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
