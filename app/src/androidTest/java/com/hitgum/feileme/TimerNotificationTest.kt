package com.hitgum.feileme

import android.app.Notification
import androidx.core.app.NotificationCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.Stopwatch
import com.hitgum.feileme.data.TimerClock
import com.hitgum.feileme.feature.timer.timerNotification
import org.junit.Assert.*
import org.junit.Test

class TimerNotificationTest {
    @Test fun pausedTimerKeepsLiveRequestAndControlsWithoutTicking() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val paused = context.timerNotification(Stopwatch(System.currentTimeMillis(), 22999, null))
        assertEquals(R.drawable.ic_timer_pause, paused.smallIcon.resId)
        assertNull(paused.getLargeIcon())
        assertTrue(NotificationCompat.isRequestPromotedOngoing(paused))
        assertTrue(paused.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertFalse(paused.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals("00:22", NotificationCompat.getShortCriticalText(paused))
        assertEquals("已暂停 · 00:22", paused.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(listOf("继续", "结束"), paused.actions.map { it.title.toString() })
    }

    @Test fun onlyOneElapsedTimeInExpandedNotification() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = TimerClock.now(context)
        val timer = Stopwatch(now.wall, 22000, now)
        val island = context.timerNotification(timer, "00:22")
        assertEquals(R.drawable.ic_timer_stopwatch, island.smallIcon.resId)
        assertNull(island.getLargeIcon())
        assertEquals("00:22", island.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("00:22", NotificationCompat.getShortCriticalText(island))
        assertFalse(island.extras.getBoolean(Notification.EXTRA_SHOW_WHEN))
        assertFalse(island.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(NotificationCompat.isRequestPromotedOngoing(island))

        val standard = context.timerNotification(timer)
        assertEquals("计时中", standard.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(standard.extras.getBoolean(Notification.EXTRA_SHOW_WHEN))
        assertTrue(standard.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
    }
}
