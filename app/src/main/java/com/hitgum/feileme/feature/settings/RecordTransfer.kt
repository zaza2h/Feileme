package com.hitgum.feileme.feature.settings

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.LocalHaptics
import com.hitgum.feileme.data.*
import kotlinx.coroutines.*
import java.time.ZoneId

internal data class TransferActions(val open: () -> Unit, val export: () -> Unit, val zhengqi: () -> Unit = {},
    val backup: () -> Unit = {})
internal val LocalTransfer = staticCompositionLocalOf { TransferActions({}, {}) }

internal sealed interface TransferState {
    data class Restore(val backup: Backup, val added: Int, val range: String) : TransferState
    data object Busy : TransferState
    data object Export : TransferState
    data class Preview(val records: List<FeilemeRecord>, val added: Int, val byDayIn: ZoneId? = null) : TransferState
    data class Result(val message: Int, val count: Int = 0) : TransferState
}

internal class RecordTransfer(app: Application, private val store: RecordStore) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, RecordStore.get(app))
    private val resolver = app.contentResolver
    var state by mutableStateOf<TransferState?>(null)
        private set
    private var lastReported: TransferState.Result? = null

    // Results survive rotation and relocking. Only signal each completed operation once.
    fun markReported(result: TransferState.Result): Boolean {
        if (lastReported === result) return false
        lastReported = result
        return true
    }

    fun dismiss() { state = null }

    private fun runTransfer(error: Int, task: suspend () -> TransferState) {
        if (state == TransferState.Busy) return
        state = TransferState.Busy
        viewModelScope.launch {
            state = try {
                withContext(Dispatchers.IO) { task() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                TransferState.Result(error)
            }
        }
    }

    fun backup(uri: Uri) = runTransfer(R.string.backup_failed) {
        getApplication<Application>().writeBackup(uri, store)
        TransferState.Result(R.string.backup_done)
    }

    fun inspect(uri: Uri) = runTransfer(R.string.backup_invalid) {
        val backup = checkNotNull(resolver.openInputStream(uri)).use { Backup.read(it) }
        val zone = ZoneId.systemDefault()
        val dates = backup.records.map { it.local(zone).toLocalDate() }
        val range = if (dates.isEmpty()) "无记录" else "${dates.min()} 至 ${dates.max()}"
        TransferState.Restore(backup, missingRecords(store.load(), backup.records).size, range)
    }

    fun restore(preview: TransferState.Restore) = runTransfer(R.string.merge_failure) {
        val added = store.merge(preview.backup.records)
        val saved = runCatching {
            preview.backup.applyTo(getApplication<Application>().userPreferences)
        }.getOrDefault(false)
        TransferState.Result(if (saved) R.string.restore_done else R.string.restore_partial, added)
    }

    fun requestExport() = runTransfer(R.string.export_failure) {
        when (store.load().size) {
            0 -> TransferState.Result(R.string.export_empty)
            in 1..RecordCsv.maxRecords -> TransferState.Export
            else -> TransferState.Result(R.string.transfer_limit)
        }
    }

    fun export(uri: Uri) = runTransfer(R.string.export_failure) {
        val records = store.load()
        checkNotNull(resolver.openOutputStream(uri, "wt")).use { RecordCsv.write(records, it) }
        TransferState.Result(R.string.export_success, records.size)
    }

    fun preview(uri: Uri, fromZhengqi: Boolean = false) = runTransfer(
        if (fromZhengqi) R.string.zhengqi_failure else R.string.import_failure
    ) {
        val zone = if (fromZhengqi) ZoneId.systemDefault() else null
        val records = checkNotNull(resolver.openInputStream(uri)).use {
            if (zone == null) RecordCsv.read(it) else ZhengqiBackup.read(it, zone)
        }
        if (records.isEmpty()) return@runTransfer TransferState.Result(R.string.zhengqi_empty)
        val added = missingRecords(store.load(), records, zone).size
        if (added == 0) TransferState.Result(R.string.nothing_new, records.size)
        else TransferState.Preview(records, added, zone)
    }

    fun merge(preview: TransferState.Preview) = runTransfer(R.string.merge_failure) {
        TransferState.Result(R.string.import_success, store.merge(preview.records, preview.byDayIn))
    }
}

@Composable
internal fun TransferDialog(transfer: RecordTransfer, chooseLocation: () -> Unit) {
    val state = transfer.state ?: return
    val haptics = LocalHaptics.current
    if (state is TransferState.Result) {
        LaunchedEffect(state) {
            if (transfer.markReported(state)) {
                when (state.message) {
                    R.string.import_success -> haptics.confirm()
                    R.string.import_failure, R.string.zhengqi_failure, R.string.merge_failure,
                    R.string.export_failure, R.string.transfer_limit -> haptics.failure()
                }
            }
        }
    }
    if (state == TransferState.Busy) {
        AlertDialog(
            onDismissRequest = {}, confirmButton = {},
            title = { Text(stringResource(R.string.transfer_busy)) },
            text = { LinearProgressIndicator() }
        )
        return
    }
    val activity = androidx.activity.compose.LocalActivity.current
    fun close() {
        transfer.dismiss()
        if (state is TransferState.Result &&
            state.message in listOf(R.string.restore_done, R.string.restore_partial)) activity?.recreate()
    }
    val title = when (state) {
        is TransferState.Restore -> R.string.restore_title
        TransferState.Export -> R.string.export_records
        is TransferState.Preview -> if (state.byDayIn == null) R.string.import_records else R.string.import_zhengqi
        else -> R.string.transfer_result
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text(stringResource(title)) },
        text = {
            val message = when (state) {
                is TransferState.Restore -> stringResource(R.string.restore_preview,
                    state.range, state.backup.records.size, state.added)
                TransferState.Export -> stringResource(R.string.export_warning)
                is TransferState.Preview -> if (state.byDayIn != null) {
                    val zw = remember(state) { state.records.count { it.type == RecordType.MASTURBATION } }
                    stringResource(R.string.zhengqi_preview, zw, state.records.size - zw,
                        state.added, state.records.size - state.added, state.byDayIn.id)
                } else stringResource(
                    R.string.import_preview, state.records.size, state.added, state.records.size - state.added
                )
                is TransferState.Result -> stringResource(state.message, state.count)
                TransferState.Busy -> return@AlertDialog
            }
            Text(message, Modifier.verticalScroll(rememberScrollState()))
        },
        dismissButton = {
            if (state !is TransferState.Result) {
                TextButton(onClick = ::close) { Text(stringResource(R.string.cancel)) }
            }
        },
        confirmButton = {
            when (state) {
                is TransferState.Restore -> TextButton(onClick = { transfer.restore(state) }) {
                    Text("确认恢复")
                }
                TransferState.Export -> TextButton(onClick = {
                    transfer.dismiss()
                    chooseLocation()
                }) { Text(stringResource(R.string.choose_location)) }
                is TransferState.Preview -> TextButton(onClick = { transfer.merge(state) }) {
                    Text(stringResource(R.string.merge_records))
                }
                else -> TextButton(onClick = ::close) { Text(stringResource(android.R.string.ok)) }
            }
        }
    )
}
