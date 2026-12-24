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
