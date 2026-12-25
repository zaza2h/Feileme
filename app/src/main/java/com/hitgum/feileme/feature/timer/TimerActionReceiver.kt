package com.hitgum.feileme.feature.timer

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import com.hitgum.feileme.BuildConfig
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.data.Stopwatch
import com.hitgum.feileme.data.TimerAction
import com.hitgum.feileme.data.TimerClock
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class NoticeAction(val label: String) {
    Pause("暂停"), Resume("继续"), End("结束"), Cancel("取消"), Confirm("确认结束");

    val changesTimer get() = this == Pause || this == Resume || this == Confirm
}

// The identifier participates in PendingIntent identity. Old buttons cannot target a new session.
internal fun Stopwatch.noticeKey() =
    "$started/$accumulated/${anchor?.boot}/${anchor?.ticks}"

internal data class EndPrompt(val timer: Stopwatch, val deadline: Long) {
    fun accepts(current: Stopwatch?, now: Long, token: Long) =
        timer == current && now < deadline && token == deadline

    companion object {
        const val TIMEOUT_MS = 5000L
    }
}

// Both notification rendering and action dispatch run on the main thread.
internal object TimerActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var prompt: EndPrompt? = null
    private var timeout: Job? = null

    fun current(timer: Stopwatch?): EndPrompt? {
        val request = prompt ?: return null
        if (request.timer != timer || SystemClock.elapsedRealtime() >= request.deadline) clear()
        return prompt
    }

    private fun clear() {
        prompt = null
        timeout?.cancel()
        timeout = null
    }

    private fun ask(context: Context, store: RecordStore, timer: Stopwatch) {
        val request = EndPrompt(timer, SystemClock.elapsedRealtime() + EndPrompt.TIMEOUT_MS)
        prompt = request
        // Do not block the broadcast queue while awaiting the user's second tap.
        timeout = scope.launch {
            delay(EndPrompt.TIMEOUT_MS)
            if (prompt === request) {
                prompt = null
                context.showTimer(store.stopwatch.value)
            }
        }
    }

    fun receive(context: Context, intent: Intent, done: () -> Unit) {
        val now = TimerClock.now(context)
        scope.launch {
            try {
                lock.withLock {
                    val store = RecordStore.get(context)
                    store.load()
                    val timer = store.stopwatch.value
                    if (timer == null || timer.noticeKey() != intent.getStringExtra("timer")) {
                        context.showTimer(timer)
                        return@withLock
                    }
                    val action = NoticeAction.entries.firstOrNull { it.name == intent.action } ?: return@withLock
                    val request = current(timer)
                    if (request != null) {
                        if (!request.accepts(timer, now.ticks, intent.getLongExtra("deadline", -1))) return@withLock
                        clear()
                        if (action == NoticeAction.Confirm) store.updateTimer(timer, TimerAction.Finish, now)
                    } else when (action) {
                        NoticeAction.Pause -> if (timer.running) store.updateTimer(timer, TimerAction.Pause, now)
                        NoticeAction.Resume -> if (!timer.running) store.updateTimer(timer, TimerAction.Resume, now)
                        NoticeAction.End -> ask(context, store, timer)
                        NoticeAction.Cancel, NoticeAction.Confirm -> Unit // stale or process restarted
                    }
                    context.showTimer(store.stopwatch.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                clear()
                RecordStore.get(context).stopwatch.value?.let { context.showTimer(it) }
                Toast.makeText(context, "操作失败，请打开计时页重试", Toast.LENGTH_SHORT).show()
            } finally {
                done()
            }
        }
    }
}

internal class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (BuildConfig.TIMER_RATE != 1 || context.getSystemService(KeyguardManager::class.java).isDeviceLocked) return
        val pending = goAsync()
        TimerActions.receive(context.applicationContext, intent, pending::finish)
    }
}
