package io.github.zaza2h.hitgum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.zaza2h.hitgum.navigation.DaymarkNavHost
import io.github.zaza2h.hitgum.navigation.DaymarkRoutes
import io.github.zaza2h.hitgum.navigation.DaymarkTopLevelDestination
import io.github.zaza2h.hitgum.ui.components.MediumWindowWidthDp
import kotlinx.coroutines.launch

private const val MediumWindowHeightDp = 480

@Composable
fun DaymarkApp(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: DaymarkTopLevelDestination.Home.route
    val showNavigation = route != DaymarkRoutes.About && route != DaymarkRoutes.Changelog
    val configuration = LocalConfiguration.current
    val useRail = configuration.screenWidthDp >= MediumWindowWidthDp &&
        configuration.screenHeightDp >= MediumWindowHeightDp

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val recordMessage = stringResource(R.string.record_not_ready)
    val dismissLabel = stringResource(R.string.dismiss)

    val navigateTo: (DaymarkTopLevelDestination) -> Unit = { destination ->
        if (destination.route != route) {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Row(Modifier.fillMaxSize()) {
        if (showNavigation && useRail) {
            WideNavigationRail(
                modifier = Modifier.fillMaxHeight(),
                arrangement = Arrangement.Center
            ) {
                DaymarkTopLevelDestination.entries.forEach { destination ->
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = destination.route == route,
                        onClick = { navigateTo(destination) },
                        icon = { DestinationIcon(destination, route == destination.route) },
                        label = { Text(stringResource(destination.labelRes)) }
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                (if (useRail && showNavigation) WindowInsetsSides.End else WindowInsetsSides.Horizontal) +
                    WindowInsetsSides.Bottom
            ),
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (showNavigation && !useRail) {
                    ShortNavigationBar {
                        DaymarkTopLevelDestination.entries.forEach { destination ->
                            ShortNavigationBarItem(
                                selected = destination.route == route,
                                onClick = { navigateTo(destination) },
                                icon = { DestinationIcon(destination, route == destination.route) },
                                label = { Text(stringResource(destination.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            DaymarkNavHost(
                navController = navController,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                onRecordRequest = {
                    scope.launch {
                        if (snackbar.currentSnackbarData == null) {
                            snackbar.showSnackbar(message = recordMessage, actionLabel = dismissLabel)
                        }
                    }
                },
                dynamicColor = dynamicColor,
                onDynamicColorChange = onDynamicColorChange
            )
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
