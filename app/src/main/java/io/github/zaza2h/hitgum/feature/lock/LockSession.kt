package io.github.zaza2h.hitgum.feature.lock

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import io.github.zaza2h.hitgum.R

internal enum class UnlockMethod(@StringRes val label: Int) {
    SYSTEM(R.string.unlock_system), CREDENTIAL(R.string.unlock_credential)
}

internal enum class LockDelay(@StringRes val label: Int, val millis: Long?) {
    IMMEDIATE(R.string.lock_immediate, 0),
    MINUTE(R.string.lock_minute, 60_000),
    FIVE_MINUTES(R.string.lock_five_minutes, 300_000),
    RESTART(R.string.lock_restart, null)
}

internal data class LockOptions(
    val enabled: Boolean = false,
    val method: UnlockMethod = UnlockMethod.SYSTEM,
    val delay: LockDelay = LockDelay.IMMEDIATE
) {
    fun save(prefs: SharedPreferences) {
        prefs.edit {
            putBoolean("lock_enabled", enabled)
            putString("unlock_method", method.name)
            putString("lock_delay", delay.name)
        }
    }

    companion object {
        fun load(prefs: SharedPreferences) = LockOptions(
            enabled = prefs.getBoolean("lock_enabled", false),
            method = UnlockMethod.entries.firstOrNull { it.name == prefs.getString("unlock_method", null) }
                ?: UnlockMethod.SYSTEM,
            delay = LockDelay.entries.firstOrNull { it.name == prefs.getString("lock_delay", null) }
                ?: LockDelay.IMMEDIATE
        )
    }
}

// Only the options persist. A recreated process must authenticate even when
// Android restores the previous activity's navigation and saved state.
internal class LockSession : ViewModel() {
    var unlocked by mutableStateOf(false)
        private set
    private var stoppedAt: Long? = null

    fun authenticated() {
        unlocked = true
        stoppedAt = null
    }

    fun invalidate() {
        unlocked = false
        stoppedAt = null
    }

    fun background(now: Long) {
        if (unlocked) stoppedAt = now
    }

    fun foreground(now: Long, delay: LockDelay) {
        val since = stoppedAt ?: return
        stoppedAt = null
        if (delay.millis != null && now - since >= delay.millis) unlocked = false
    }
}
