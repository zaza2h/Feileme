package com.hitgum.feileme.data

import android.content.Context
import com.hitgum.feileme.BuildConfig
import android.os.SystemClock
import android.provider.Settings
import java.time.Instant
import java.util.Locale

internal data class TimerClock(val wall: Long, val ticks: Long, val boot: Int) {
    companion object {
        fun now(context: Context) = TimerClock(
            System.currentTimeMillis(), SystemClock.elapsedRealtime(),
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        )
    }
}

internal enum class TimerAction { Start, Pause, Resume, Finish, Discard }

internal data class Stopwatch(
    val started: Long,
    val accumulated: Long,
    val anchor: TimerClock?
) {
    val running get() = anchor != null

    fun elapsed(ticks: Long): Long =
        accumulated + (anchor?.let { (ticks - it.ticks).coerceAtLeast(0) * BuildConfig.TIMER_RATE } ?: 0L)

    // Only fall back to wall time when a reboot has reset the monotonic clock.
    fun recover(now: TimerClock): Stopwatch {
        if (anchor == null || (anchor.boot == now.boot && now.ticks >= anchor.ticks)) return this
        return copy(accumulated = accumulated + (now.wall - anchor.wall).coerceAtLeast(0) * BuildConfig.TIMER_RATE, anchor = now)
    }

    fun pause(now: TimerClock) = copy(accumulated = elapsed(now.ticks), anchor = null)

    fun record(now: TimerClock) =
        FeilemeRecord(0, Instant.ofEpochMilli(now.wall), durationMs = elapsed(now.ticks))
}

internal fun timerText(ms: Long): String {
    val seconds = ms / 1000
    return if (seconds < 3600) String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
    else String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}
