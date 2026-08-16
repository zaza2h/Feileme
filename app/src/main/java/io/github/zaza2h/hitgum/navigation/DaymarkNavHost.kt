package io.github.zaza2h.hitgum.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import io.github.zaza2h.hitgum.feature.calendar.CalendarScreen
import io.github.zaza2h.hitgum.feature.home.HomeScreen
import io.github.zaza2h.hitgum.feature.settings.AboutScreen
import io.github.zaza2h.hitgum.feature.settings.ChangelogScreen
import io.github.zaza2h.hitgum.feature.settings.SettingsScreen
import io.github.zaza2h.hitgum.feature.statistics.StatisticsScreen

@Composable
fun DaymarkNavHost(
    navController: NavHostController,
    contentPadding: PaddingValues,
    onRecordRequest: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = DaymarkTopLevelDestination.Home.route,
        modifier = Modifier.padding(contentPadding)
    ) {
        composable(DaymarkTopLevelDestination.Home.route) {
            HomeScreen(
                onOpenSettings = { navController.navigate(DaymarkRoutes.Settings) },
                onRecord = onRecordRequest
            )
        }
        composable(DaymarkTopLevelDestination.Calendar.route) {
            CalendarScreen()
        }
        composable(DaymarkTopLevelDestination.Statistics.route) {
            StatisticsScreen()
        }
        composable(DaymarkRoutes.Settings) {
            SettingsScreen(
                onBack = navController::navigateUp,
                onOpenAbout = { navController.navigate(DaymarkRoutes.About) }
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
