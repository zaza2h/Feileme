package io.github.zaza2h.hitgum.ui.theme

import android.content.SharedPreferences
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal val LocalDisplaySettings = compositionLocalOf { DisplaySettings() }

internal class DisplaySettings(private val preferences: SharedPreferences? = null) {
    var pureBlack by mutableStateOf(preferences?.getBoolean("pure_black", false) ?: false)
        private set
    var showLevel by mutableStateOf(preferences?.getBoolean("show_level", true) ?: true)
        private set
    var showExperience by mutableStateOf(preferences?.getBoolean("show_experience", true) ?: true)
        private set

    fun changeBlack(value: Boolean) {
        pureBlack = value
        preferences?.edit()?.putBoolean("pure_black", value)?.apply()
    }

    fun changeLevel(value: Boolean) {
        showLevel = value
        preferences?.edit()?.putBoolean("show_level", value)?.apply()
    }

    fun changeExperience(value: Boolean) {
        showExperience = value
        preferences?.edit()?.putBoolean("show_experience", value)?.apply()
    }
}
