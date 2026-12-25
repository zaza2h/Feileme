package com.hitgum.feileme.feature.timer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hitgum.feileme.R
import com.hitgum.feileme.BuildConfig
import com.hitgum.feileme.data.*
import com.hitgum.feileme.ui.components.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
internal fun TimerShortcut(timer: Stopwatch?, open: () -> Unit) {
    TextButton(onClick = open) {
        Icon(painterResource(R.drawable.ic_clock), "计时", Modifier.size(24.dp))
        if (timer != null) {
            var visible by remember { mutableStateOf(false) }
            LifecycleResumeEffect(Unit) {
                visible = true
                onPauseOrDispose { visible = false }
            }
            var elapsed by remember(timer) { mutableLongStateOf(timer.elapsed(SystemClock.elapsedRealtime())) }
            LaunchedEffect(timer, visible) {
                while (visible && timer.running) {
                    elapsed = timer.elapsed(SystemClock.elapsedRealtime())
                    delay(if (BuildConfig.TIMER_RATE > 1) 100L else 1000 - elapsed % 1000)
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(timerText(elapsed), maxLines = 1, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
        }
    }
}

private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private fun Instant.label() = atZone(ZoneId.systemDefault()).format(dateTime)

private const val BackgroundHintSeen = "timer_background_hint_seen"

@Composable
private fun TimerBackgroundHint() {
    val context = LocalContext.current
    val preferences = context.userPreferences
    var visible by remember(preferences) {
        mutableStateOf(!preferences.getBoolean(BackgroundHintSeen, false))
    }
    if (!visible) return

    fun dismiss() {
        visible = false
        preferences.edit().putBoolean(BackgroundHintSeen, true).apply()
    }
    FeilemeAlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text("后台计时提示") },
        text = {
            Text(
                "部分手机会限制应用在后台运行。如果切换应用后实时通知的时间不再更新，可以在「飞了么」的耗电管理中允许后台活动。",
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null))
                try {
                    context.startActivity(intent)
                    dismiss()
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "请在系统设置中搜索「飞了么」", Toast.LENGTH_LONG).show()
                } catch (_: SecurityException) {
                    Toast.makeText(context, "请在系统设置中搜索「飞了么」", Toast.LENGTH_LONG).show()
                }
            }) { Text("前往设置") }
        },
        dismissButton = { TextButton(onClick = ::dismiss) { Text("知道了") } }
    )
}

@Composable
internal fun TimerScreen(
    activeTimer: Stopwatch?, records: List<FeilemeRecord>, store: RecordStore, enabled: Boolean,
    modifier: Modifier, onBack: () -> Unit, onHistory: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val controller = store.controller
    val busy by controller.saving.collectAsState()
    val finish by controller.timerFinish.collectAsState()
    val timer = finish?.timer ?: activeTimer
    val openedIdle = remember { timer == null }
    val saving = busy || finish != null
    val failed by controller.timerFailed.collectAsState()
    var discarding by remember(timer) { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) context.showTimer(store.stopwatch.value)
    }
    fun change(action: TimerAction) {
        controller.changeTimer(timer, action, TimerClock.now(context))
        haptics.tick()
        if (BuildConfig.TIMER_RATE == 1 && action == TimerAction.Start && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val height = LocalConfiguration.current.screenHeightDp.dp
    val topSpacing = ((height - 680.dp) * .32f).coerceIn(8.dp, 92.dp)
    // Keep the previous summary behind the result dialog until it is dismissed.
    val history = remember(timer?.started, if (timer == null) records else null) { records }
    val title = if (BuildConfig.TIMER_RATE > 1) "计时  ×${BuildConfig.TIMER_RATE}" else "计时"
    FeilemeScreen(title, modifier, onBack, actions = {
        IconButton(onClick = onHistory) {
            Icon(painterResource(R.drawable.ic_timer_history), contentDescription = "计时历史")
        }
    }) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = topSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
                TimerDial(timer, finish?.elapsed)
                Spacer(Modifier.height(32.dp))
                // Reset both buttons together on dismissal, without a half-collapsed End button.
                val split by key(finish != null) {
                    animateFloatAsState(if (timer == null) 0f else 1f,
                        androidx.compose.animation.core.tween(260), label = "计时按钮")
                }
                Row(Modifier.widthIn(max = 380.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val running = timer?.running == true
                    FeilemeActionButton(
                        label = when {
                            timer == null -> "开始"
                            running -> "暂停"
                            else -> "继续"
                        },
                        icon = {
                            if (running) Icon(painterResource(R.drawable.ic_timer_pause), null)
                            else Icon(Icons.Rounded.PlayArrow, null)
                        },
                        enabled = enabled || saving,
                        saving = saving,
                        modifier = Modifier.weight(2f - split),
                        onClick = {
                            change(when {
                                timer == null -> TimerAction.Start
                                running -> TimerAction.Pause
                                else -> TimerAction.Resume
                            })
                        }
                    )
                    if (split > 0f) {
                        Spacer(Modifier.width(12.dp * split))
                        FeilemeActionButton(
                            label = "结束",
                            icon = { Icon(painterResource(R.drawable.ic_timer_stop), null) },
                            enabled = (enabled || saving) && timer != null && split > .95f,
                            saving = saving,
                            modifier = Modifier.weight(split),
                            tonal = true,
                            showContent = split > .95f,
                            onClick = { change(TimerAction.Finish) }
                        )
                    }
                }
                if (timer?.running == false) {
                    TextButton(onClick = { discarding = true }, enabled = enabled && !saving) { Text("放弃计时") }
                }
                Text("结束后自动保存一次记录", Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { TimerStats(history) }
    }
    if (openedIdle && timer == null && !saving && !failed && BuildConfig.TIMER_RATE == 1 &&
        needsTimerTextUpdates(Build.VERSION.SDK_INT)) {
        TimerBackgroundHint()
    }
    if (discarding) FeilemeAlertDialog(
        onDismissRequest = { discarding = false },
        title = { Text("放弃本次计时？") },
        text = { Text("本次时长不会保存，也不会增加记录。") },
        confirmButton = { TextButton(onClick = { discarding = false; change(TimerAction.Discard) }) { Text("放弃") } },
        dismissButton = { TextButton(onClick = { discarding = false }) { Text("取消") } }
    )
    if (failed) FeilemeAlertDialog(
        onDismissRequest = controller::dismissTimerResult,
        title = { Text("计时操作失败") },
        text = { Text("请检查存储空间后重试。") },
        confirmButton = { TextButton(onClick = controller::dismissTimerResult) { Text("知道了") } }
    )
    finish?.let { saved ->
        val record = saved.record ?: return@let
        LaunchedEffect(saved) { haptics.record() }
        FeilemeAlertDialog(
            onDismissRequest = controller::dismissTimerResult,
            title = { Text("已保存一次记录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(precise(saved.elapsed), style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text("开始  " + Instant.ofEpochMilli(saved.timer.started).label())
                    Text("结束  " + record.time.label())
                }
            },
            confirmButton = { TextButton(onClick = controller::dismissTimerResult) { Text("完成") } }
        )
    }
}

private fun precise(ms: Long) = timerText(ms) + "." + (ms / 10 % 100).toString().padStart(2, '0')

@Composable
private fun TimerStats(records: List<FeilemeRecord>) {
    val stats = remember(records) {
        val durations = records.mapNotNull { it.durationMs }
        listOf(
            "上次时长" to durations.lastOrNull(),
            "平均时长" to durations.takeIf { it.isNotEmpty() }?.average()?.toLong(),
            "最长时长" to durations.maxOrNull()
        ).map { (label, value) -> label to (value?.let(::timerText) ?: "—") }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(Modifier.widthIn(max = 380.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
                val fontScale = LocalDensity.current.fontScale
                val cellWidth = maxOf(80, stats.maxOf { it.second.length } * 12 + 8).dp
                val stacked = maxWidth < cellWidth * 3 * fontScale
                val narrow = maxWidth < (cellWidth + 80.dp) * fontScale + 16.dp
                if (stacked) {
                    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        stats.forEach { (label, value) ->
                            val line = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                            if (narrow) {
                                Column(line) {
                                    StatLabel(label)
                                    StatValue(value)
                                }
                            } else {
                                Row(line, horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    StatLabel(label)
                                    StatValue(value)
                                }
                            }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        stats.forEachIndexed { index, (label, value) ->
                            if (index > 0) VerticalDivider(Modifier.height(32.dp))
                            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {},
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                StatLabel(label)
                                StatValue(value)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLabel(label: String) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatValue(value: String) {
    Text(value, style = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"
    ), color = MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun TimerHistory(records: List<FeilemeRecord>, modifier: Modifier, onBack: () -> Unit) {
    val history = remember(records) { records.filter { it.durationMs != null }.asReversed() }
    FeilemeScreen("计时历史", modifier, onBack, itemSpacing = 8.dp) {
        if (history.isEmpty()) item { Text("还没有计时记录", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else {
            item { Text("共 ${history.size} 次", Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface) }
            items(history, key = { it.id }) { row ->
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(precise(row.durationMs!!), style = MaterialTheme.typography.titleLarge)
                        Text(if (row.exact) row.time.label() else row.local(ZoneId.systemDefault()).toLocalDate().toString(),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
