package io.github.zaza2h.hitgum.ui.theme

import androidx.annotation.StringRes
import io.github.zaza2h.hitgum.R

enum class ThemeMode(val key: String, @StringRes val label: Int) {
    SYSTEM("system", R.string.theme_system),
    LIGHT("light", R.string.theme_light),
    DARK("dark", R.string.theme_dark);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
