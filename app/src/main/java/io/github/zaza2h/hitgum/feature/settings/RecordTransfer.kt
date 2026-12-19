package io.github.zaza2h.hitgum.feature.settings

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
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.LocalHaptics
import io.github.zaza2h.hitgum.data.*
import kotlinx.coroutines.*
import java.time.ZoneId

internal data class TransferActions(val open: () -> Unit, val export: () -> Unit, val zhengqi: () -> Unit = {})
internal val LocalTransfer = staticCompositionLocalOf { TransferActions({}, {}) }

internal sealed interface TransferState {
    data object Busy : TransferState
    data object Export : TransferState
    data class Preview(val records: List<DaymarkRecord>, val added: Int, val byDayIn: ZoneId? = null) : TransferState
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
    val title = when (state) {
        TransferState.Export -> R.string.export_records
        is TransferState.Preview -> if (state.byDayIn == null) R.string.import_records else R.string.import_zhengqi
        else -> R.string.transfer_result
    }
    AlertDialog(
        onDismissRequest = transfer::dismiss,
        title = { Text(stringResource(title)) },
        text = {
            val message = when (state) {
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
                TextButton(onClick = transfer::dismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
        confirmButton = {
            when (state) {
                TransferState.Export -> TextButton(onClick = {
                    transfer.dismiss()
                    chooseLocation()
                }) { Text(stringResource(R.string.choose_location)) }
                is TransferState.Preview -> TextButton(onClick = { transfer.merge(state) }) {
                    Text(stringResource(R.string.merge_records))
                }
                else -> TextButton(onClick = transfer::dismiss) { Text(stringResource(android.R.string.ok)) }
            }
        }
    )
}
