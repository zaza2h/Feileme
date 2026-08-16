package io.github.zaza2h.hitgum

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.zaza2h.hitgum.navigation.DaymarkNavHost
import io.github.zaza2h.hitgum.navigation.DaymarkRoutes
import io.github.zaza2h.hitgum.navigation.DaymarkTopLevelDestination
import kotlinx.coroutines.launch

private val SecondaryRoutes = setOf(
    DaymarkRoutes.Settings,
    DaymarkRoutes.About,
    DaymarkRoutes.Changelog
)

@Composable
fun DaymarkApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val recordMessage = stringResource(R.string.record_not_ready)
    val dismissLabel = stringResource(R.string.dismiss)
    val isSecondaryPage = currentDestination?.route?.let { it in SecondaryRoutes } == true

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isSecondaryPage) {
                NavigationBar {
                    DaymarkTopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                androidx.compose.material3.Icon(
                                    imageVector = destination.icon,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        DaymarkNavHost(
            navController = navController,
            contentPadding = innerPadding,
            onRecordRequest = {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = recordMessage,
                        actionLabel = dismissLabel
                    )
                }
            }
        )
    }
}
