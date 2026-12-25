package com.hitgum.feileme.feature.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan
import androidx.core.app.NotificationCompat
import com.hitgum.feileme.MainActivity
import com.hitgum.feileme.R
import com.hitgum.feileme.data.Stopwatch
import com.hitgum.feileme.data.timerText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal const val OpenTimer = "com.hitgum.feileme.OPEN_TIMER"
private const val Channel = "stopwatch"
internal const val NotificationId = 631

private val startFormat = DateTimeFormatter.ofPattern("HH:mm")

internal fun Stopwatch.noticeTitle(confirming: Boolean, islandTime: String? = null): String {
    val status = when {
        confirming -> "确认结束计时？"
        running -> islandTime ?: "计时中"
        else -> "已暂停"
    }
    return if (running) status else "$status · ${timerText(accumulated)}"
}

internal fun Stopwatch.noticeBody(confirming: Boolean, zone: ZoneId): String {
    if (confirming) return "${EndPrompt.TIMEOUT_MS / 1000} 秒后自动取消"
    val start = Instant.ofEpochMilli(started).atZone(zone).format(startFormat)
    return "开始于 $start"
}

internal fun Context.showTimer(timer: Stopwatch?) {
    TimerActions.current(timer)
    val manager = getSystemService(NotificationManager::class.java)
    val enabled = manager.areNotificationsEnabled()
    if (timer?.running != true || !enabled) {
        TimerIslandService.stopUpdates(keepPaused = timer != null && enabled)
    }
    if (timer == null) {
        manager.cancel(NotificationId)
        return
    }
    if (!enabled) return
    manager.createNotificationChannel(NotificationChannel(Channel, "计时", NotificationManager.IMPORTANCE_LOW))
    if (timer.running && TimerIslandService.startUpdates(this)) return
    try {
        manager.notify(NotificationId, timerNotification(timer))
    } catch (_: SecurityException) {
        // Notification permission may have been revoked.
    }
}

internal fun Context.timerNotification(timer: Stopwatch, islandTime: String? = null): Notification {
    val prompt = TimerActions.current(timer)
    val intent = Intent(this, MainActivity::class.java).setAction(OpenTimer)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val elapsed = timer.elapsed(SystemClock.elapsedRealtime())
    fun button(action: NoticeAction): NotificationCompat.Action {
        val key = timer.noticeKey()
        val deadline = prompt?.deadline ?: -1L
        val command = Intent(this, TimerActionReceiver::class.java)
            .setAction(action.name)
            .setIdentifier("$key/$deadline")
            .putExtra("timer", key)
            .putExtra("deadline", deadline)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        val pending = PendingIntent.getBroadcast(this, 0, command, PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action.Builder(0, action.label, pending)
            // Requesting system authentication also collapses the shade on some unlocked devices.
            // Only actions that change the stopwatch need to invoke the unlock flow.
            .setAuthenticationRequired(action.changesTimer)
            .setShowsUserInterface(false)
            .setAllowGeneratedReplies(false)
            .build()
    }
    val title = timer.noticeTitle(prompt != null, islandTime)
    val timeInTitle = timer.running && islandTime != null && prompt == null
    val showChronometer = timer.running && !timeInTitle
    val displayTitle = if (timeInTitle) SpannableString(title).apply {
        setSpan(TypefaceSpan("monospace"), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    } else title
    val builder = NotificationCompat.Builder(this, Channel)
        .setSmallIcon(if (timer.running) R.drawable.ic_timer_stopwatch else R.drawable.ic_timer_pause)
        .setContentIntent(PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        .setContentTitle(displayTitle)
        .setContentText(timer.noticeBody(prompt != null, ZoneId.systemDefault()))
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setOngoing(true)
        .setSilent(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(showChronometer)
        .setUsesChronometer(showChronometer)
        .setRequestPromotedOngoing(true)
    if (timer.running) builder.setWhen(System.currentTimeMillis() - elapsed)
    if (!timer.running) builder.setShortCriticalText(timerText(timer.accumulated))
    else if (islandTime != null) builder.setShortCriticalText(islandTime)
    if (prompt != null) {
        builder.addAction(button(NoticeAction.Cancel)).addAction(button(NoticeAction.Confirm))
    } else {
        builder.addAction(button(if (timer.running) NoticeAction.Pause else NoticeAction.Resume))
            .addAction(button(NoticeAction.End))
    }
    return builder.build()
}
