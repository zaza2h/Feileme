package io.github.zaza2h.hitgum.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.zaza2h.hitgum.R

object DaymarkRoutes {
    const val Main = "main"
    const val Settings = "settings"
    const val About = "about"
    const val Changelog = "changelog"
}

enum class DaymarkTopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    Home("home", R.string.nav_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Calendar("calendar", R.string.nav_calendar, Icons.Outlined.DateRange, Icons.Rounded.DateRange),
    Statistics(
        "statistics",
        R.string.nav_statistics,
        Icons.AutoMirrored.Outlined.List,
        Icons.AutoMirrored.Rounded.List
    ),
    Settings(DaymarkRoutes.Settings, R.string.settings, Icons.Outlined.Settings, Icons.Rounded.Settings)
}
