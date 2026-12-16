package io.github.zaza2h.hitgum.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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

private val SecondarySettingsRoutes = setOf(DaymarkRoutes.About, DaymarkRoutes.Changelog)
private const val SettingsSlideDurationMillis = 240

@Composable
internal fun DaymarkNavHost(
    fillHours: Int,
    onFillHoursChange: (Int) -> Unit,
    navController: NavHostController,
    modifier: Modifier,
    records: List<DaymarkRecord>,
    now: ZonedDateTime,
    recordEnabled: Boolean,
    snackbar: SnackbarHostState,
    onRecordRequest: (RecordEdit) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit
) {
    val currentFillHours by rememberUpdatedState(fillHours)
    val changeFillHours by rememberUpdatedState(onFillHoursChange)
    val currentDynamicColor by rememberUpdatedState(dynamicColor)
    val record by rememberUpdatedState(onRecordRequest)
    val changeColors by rememberUpdatedState(onDynamicColorChange)
    val currentRecords by rememberUpdatedState(records)
    val homeRecords by rememberUpdatedState(remember(records) {
        records.filter { it.type == RecordType.MASTURBATION }
    })
    val currentTime by rememberUpdatedState(now)
    val canRecord by rememberUpdatedState(recordEnabled)

    NavHost(
        navController = navController,
        startDestination = DaymarkTopLevelDestination.Home.route,
        modifier = modifier,
        enterTransition = {
            if (targetState.destination.route in SecondarySettingsRoutes) {
                slideIntoContainer(SlideDirection.Start, tween(SettingsSlideDurationMillis))
            } else {
                EnterTransition.None
            }
        },
        exitTransition = {
            if (targetState.destination.route in SecondarySettingsRoutes) {
                ExitTransition.KeepUntilTransitionsFinished
            } else {
                ExitTransition.None
            }
        },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = {
            if (initialState.destination.route in SecondarySettingsRoutes) {
                slideOutOfContainer(SlideDirection.End, tween(SettingsSlideDurationMillis))
            } else {
                ExitTransition.None
            }
        }
    ) {
        composable(DaymarkTopLevelDestination.Home.route) {
            HomeScreen(
                fillHours = currentFillHours,
                records = homeRecords,
                now = currentTime,
                recordEnabled = canRecord,
                onRecord = { record(RecordEdit(RecordType.MASTURBATION, Instant.now(), currentTime.zone, 1)) }
            )
        }
        composable(DaymarkTopLevelDestination.Calendar.route) {
            CalendarScreen(
                records = currentRecords, today = currentTime.toLocalDate(), zone = currentTime.zone,
                recordEnabled = canRecord, onRecord = record
            )
        }
        composable(DaymarkTopLevelDestination.Statistics.route) {
            StatisticsScreen(
                records = currentRecords, today = currentTime.toLocalDate(),
                zone = currentTime.zone, snackbar = snackbar
            )
        }
        composable(DaymarkTopLevelDestination.Settings.route) {
            SettingsScreen(
                fillHours = currentFillHours,
                onFillHoursChange = { changeFillHours(it) },
                onOpenAbout = { navController.navigate(DaymarkRoutes.About) },
                dynamicColor = currentDynamicColor,
                onDynamicColorChange = { changeColors(it) }
            )
        }
        composable(DaymarkRoutes.About) {
            AboutScreen(
                onBack = navController::navigateUp,
                onOpenChangelog = { navController.navigate(DaymarkRoutes.Changelog) }
            )
        }
        composable(DaymarkRoutes.Changelog) {
            ChangelogScreen(onBack = navController::navigateUp)
        }
    }
}
