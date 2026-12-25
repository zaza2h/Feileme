package com.hitgum.feileme.data

import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// Owned by the store. Jobs never capture an Activity or a page.
internal class RecordController(private val store: RecordStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loading: Job? = null
    private val busy = MutableStateFlow(false)
    val saving = busy.asStateFlow()
    class Feedback(val edit: RecordEdit, val change: RecordChange?) {
        val failed get() = change == null
    }
    private val message = MutableStateFlow<Feedback?>(null)
    val feedback = message.asStateFlow()

    // Keep one snapshot from the Finish tap through the database commit and dialog dismissal.
    data class TimerFinish(val timer: Stopwatch, val elapsed: Long, val record: FeilemeRecord? = null)
    private val finishState = MutableStateFlow<TimerFinish?>(null)
    val timerFinish = finishState.asStateFlow()
    private val timerError = MutableStateFlow(false)
    val timerFailed = timerError.asStateFlow()

    fun dismissTimerResult() {
        finishState.value = null
        timerError.value = false
    }

    fun changeTimer(timer: Stopwatch?, action: TimerAction, now: TimerClock) {
        if (finishState.value != null || !busy.compareAndSet(false, true)) return
        val finish = if (action == TimerAction.Finish && timer != null)
            TimerFinish(timer, timer.elapsed(now.ticks)) else null
        finishState.value = finish
        scope.launch {
            try {
                val row = store.updateTimer(timer, action, now)
                finishState.value = if (row != null) finish?.copy(record = row) else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                finishState.value = null
                timerError.value = true
            } finally {
                busy.value = false
            }
        }
    }

    fun dismissFeedback() {
        message.value = null
    }

    fun refresh() {
        if (loading?.isActive == true) return
        loading = scope.launch {
            try {
                store.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The store exposes the failure alongside the last confirmed snapshot.
            }
        }
    }

    fun finish(result: Feedback, retry: Boolean = false) {
        if (message.compareAndSet(result, null) && result.failed && retry) save(result.edit)
    }

    fun save(edit: RecordEdit) {
        if (edit.time > Instant.now()) return
        if (store.readFailure.value != null || store.records.value == null ||
            !busy.compareAndSet(false, true)) return
        message.value = null
        scope.launch {
            try {
                message.value = Feedback(edit, store.edit(edit))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message.value = Feedback(edit, null)
            } finally {
                busy.value = false
            }
        }
    }
}
