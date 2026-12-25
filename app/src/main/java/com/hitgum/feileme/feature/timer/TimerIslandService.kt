package com.hitgum.feileme.feature.timer

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.data.timerText

// Some collapsed status chips show only text and omit the system chronometer.
internal fun needsTimerTextUpdates(sdk: Int) = sdk >= Build.VERSION_CODES.BAKLAVA

internal class TimerIslandService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { refresh() }
    private var foreground = false
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        active = this
        refresh()
        return START_NOT_STICKY
    }

    private fun refresh() {
        handler.removeCallbacks(tick)
        val timer = RecordStore.get(this).stopwatch.value
        val manager = getSystemService(NotificationManager::class.java)
        if (timer?.running != true || !manager.areNotificationsEnabled()) {
            stopUpdates(keepPaused = timer?.running == false)
            return
        }
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        val elapsed = timer.elapsed(SystemClock.elapsedRealtime())
        val notification = timerNotification(timer, if (interactive) timerText(elapsed) else null)
        try {
            if (foreground) {
                manager.notify(NotificationId, notification)
            } else {
                startForeground(NotificationId, notification)
                foreground = true
            }
        } catch (_: IllegalStateException) {
            // Background starts can be restricted. Keep the standard system chronometer.
            stopUpdates()
            manager.notify(NotificationId, timerNotification(timer))
            return
        } catch (_: SecurityException) {
            stopUpdates()
            return
        }
        if (interactive) handler.postDelayed(tick, 1000 - elapsed % 1000)
    }

    override fun onDestroy() {
        if (active === this) active = null
        handler.removeCallbacks(tick)
        unregisterReceiver(screen)
        super.onDestroy()
    }

    companion object {
        // All entry points run on the main thread, including notification button actions.
        private var active: TimerIslandService? = null

        fun startUpdates(context: Context): Boolean {
            if (!needsTimerTextUpdates(Build.VERSION.SDK_INT)) return false
            active?.let {
                it.refresh()
                return true
            }
            return try {
                context.startForegroundService(Intent(context, TimerIslandService::class.java)) != null
            } catch (_: IllegalStateException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }

        fun stopUpdates(keepPaused: Boolean = false) {
            val service = active ?: return
            active = null
            service.handler.removeCallbacks(service.tick)
            service.foreground = false
            service.stopForeground(if (keepPaused) STOP_FOREGROUND_DETACH else STOP_FOREGROUND_REMOVE)
            service.stopSelf()
        }
    }
}
