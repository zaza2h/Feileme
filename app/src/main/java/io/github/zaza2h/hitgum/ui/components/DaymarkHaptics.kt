package io.github.zaza2h.hitgum.ui.components

import android.content.SharedPreferences
import android.os.Build
import android.view.HapticFeedbackConstants as Feedback
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HapticsKey = "haptic_feedback"

internal enum class Haptic { Tick, Record, Confirm, Failure }

internal class DaymarkHaptics(
    initial: Boolean = true,
    private val persist: (Boolean) -> Unit = {},
    private val perform: (Haptic) -> Unit = {}
) {
    var enabled by mutableStateOf(initial)
        private set

    fun change(value: Boolean) {
        enabled = value
        persist(value)
    }

    private fun pulse(effect: Haptic) {
        if (enabled) perform(effect)
    }

    fun tick() = pulse(Haptic.Tick)
    fun record() = pulse(Haptic.Record)
    fun confirm() = pulse(Haptic.Confirm)
    fun failure() = pulse(Haptic.Failure)
}

internal val LocalHaptics = staticCompositionLocalOf { DaymarkHaptics() }

@Composable
internal fun rememberDaymarkHaptics(preferences: SharedPreferences): DaymarkHaptics {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    return remember(view, preferences, scope) {
        DaymarkHaptics(
            initial = preferences.getBoolean(HapticsKey, true),
            persist = { preferences.edit().putBoolean(HapticsKey, it).apply() },
            perform = { effect ->
                when (effect) {
                    Haptic.Tick -> view.performHapticFeedback(
                        if (Build.VERSION.SDK_INT >= 34) Feedback.SEGMENT_TICK else Feedback.CLOCK_TICK
                    )
                    Haptic.Record -> view.performHapticFeedback(Feedback.VIRTUAL_KEY)
                    Haptic.Confirm -> view.performHapticFeedback(Feedback.CONFIRM)
                    Haptic.Failure -> if (view.performHapticFeedback(Feedback.VIRTUAL_KEY)) {
                        scope.launch {
                            delay(90)
                            if (view.isShown && preferences.getBoolean(HapticsKey, true)) {
                                view.performHapticFeedback(Feedback.VIRTUAL_KEY)
                            }
                        }
                    }
                }
            }
        )
    }
}
