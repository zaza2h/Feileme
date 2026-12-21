package com.hitgum.feileme.navigation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.hitgum.feileme.data.FeilemeRecord
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

internal fun nextRefreshMillis(now: ZonedDateTime, anchor: Instant?): Long {
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    val millis = now.toInstant().toEpochMilli()
    val remaining = midnight.toInstant().toEpochMilli() - millis
    if (anchor == null) return remaining
    // The elapsed minute changes at the record's second, not the wall clock's.
    return minOf(remaining, 60_000L - Math.floorMod(millis - anchor.toEpochMilli(), 60_000L))
}

@Composable
internal fun pageTime(tab: FeilemeTopLevelDestination, home: List<FeilemeRecord>): ZonedDateTime {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val anchor = if (tab == FeilemeTopLevelDestination.Home) home.lastOrNull()?.takeIf { it.exact }?.time else null
    var now by remember(tab, anchor) { mutableStateOf(ZonedDateTime.now()) }
    if (tab == FeilemeTopLevelDestination.Settings) return now
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { revision++ }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_TIME_CHANGED).apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        })
        onPauseOrDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(lifecycle, tab, anchor, revision) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val sampled = ZonedDateTime.now()
                // Calendar and statistics only consume the date and zone. A second
                // clock read on tab entry shouldn't invalidate the pager mid-slide.
                if (anchor != null || sampled.zone != now.zone || sampled.toLocalDate() != now.toLocalDate()) {
                    now = sampled
                }
                delay(nextRefreshMillis(sampled, anchor))
            }
        }
    }
    return now
}
