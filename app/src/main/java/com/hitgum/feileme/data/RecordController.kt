package com.hitgum.feileme.data

import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// Owned by the store. Jobs never capture an Activity, a page or its snackbar.
internal class RecordController(private val store: RecordStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loading: Job? = null
    private val busy = MutableStateFlow(false)
    val saving = busy.asStateFlow()
    class Feedback(val edit: RecordEdit?, val change: RecordChange?, val failed: Boolean)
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

    fun save(edit: RecordEdit) {
        if (edit.time <= Instant.now()) submit(edit, null)
    }

    fun finish(result: Feedback, action: Boolean) {
        if (!message.compareAndSet(result, null) || !action) return
        if (result.failed) submit(result.edit, result.change)
        else if (result.change != null) submit(null, result.change)
    }

    private fun submit(edit: RecordEdit?, undo: RecordChange?) {
        if (store.readFailure.value != null || store.records.value == null ||
            !busy.compareAndSet(false, true)) return
        message.value = null
        scope.launch {
            try {
                message.value = if (edit != null) Feedback(edit, store.edit(edit), false)
                else {
                    store.undo(requireNotNull(undo))
                    Feedback(null, null, false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message.value = Feedback(edit, undo, true)
            } finally {
                busy.value = false
            }
        }
    }
}
