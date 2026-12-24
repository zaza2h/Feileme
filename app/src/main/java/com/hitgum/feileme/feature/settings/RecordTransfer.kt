package com.hitgum.feileme.feature.settings

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import android.app.Application
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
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
    val backup: () -> Unit = {}, val autoBackup: () -> Unit = {}, val restore: () -> Unit = {})
internal val LocalTransfer = staticCompositionLocalOf { TransferActions({}, {}) }

internal sealed interface TransferState {
    data class Restore(val backup: Backup, val added: Int, val range: String,
        val local: Backup, val records: Boolean = true, val settings: Boolean = true,
        val changed: Boolean = false) : TransferState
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

    fun dismiss() { if (state != TransferState.Busy) state = null }

    fun select(preview: TransferState.Restore) {
        if (state is TransferState.Restore) state = preview
    }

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
        val local = try {
            store.snapshot()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@runTransfer TransferState.Result(R.string.record_load_failed)
        }
        TransferState.Restore(backup, missingRecords(local.records, backup.records).size, range, local)
    }

    fun restore(preview: TransferState.Restore) {
        if (state !== preview || !(preview.records || preview.settings)) return
        runTransfer(R.string.restore_uncertain) {
            when (val result = store.restore(preview.backup, preview.local, preview.records, preview.settings)) {
                is RestoreOutcome.Changed -> preview.copy(local = result.local, added = result.count, changed = true)
                RestoreOutcome.NoSpace -> TransferState.Result(R.string.restore_space)
                RestoreOutcome.Failed -> TransferState.Result(R.string.restore_failed)
                is RestoreOutcome.Done -> TransferState.Result(when {
                    !preview.records -> R.string.restore_settings
                    !preview.settings -> R.string.restore_records
                    else -> R.string.restore_done
                }, result.count)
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
    fun close() = transfer.dismiss()
    val title = when (state) {
        TransferState.Busy -> R.string.transfer_busy
        is TransferState.Restore -> R.string.restore_title
        TransferState.Export -> R.string.export_records
        is TransferState.Preview -> if (state.byDayIn == null) R.string.import_records else R.string.import_zhengqi
        is TransferState.Result -> R.string.transfer_result
    }
    FeilemeAlertDialog(
        onDismissRequest = ::close,
        title = { Text(stringResource(title)) },
        text = {
            val message = when (state) {
                is TransferState.Restore -> {
                    RestoreOptions(state, transfer::select)
                    return@FeilemeAlertDialog
                }
                TransferState.Export -> stringResource(R.string.export_warning)
                is TransferState.Preview -> if (state.byDayIn != null) {
                    val zw = remember(state) { state.records.count { it.type == RecordType.MASTURBATION } }
                    stringResource(R.string.zhengqi_preview, zw, state.records.size - zw,
                        state.added, state.records.size - state.added, state.byDayIn.id)
                } else stringResource(
                    R.string.import_preview, state.records.size, state.added, state.records.size - state.added
                )
                is TransferState.Result -> stringResource(state.message, state.count)
                TransferState.Busy -> {
                    LinearProgressIndicator()
                    return@FeilemeAlertDialog
                }
            }
            Text(message, Modifier.verticalScroll(rememberScrollState()))
        },
        dismissButton = {
            if (state !is TransferState.Result && state != TransferState.Busy) {
                TextButton(onClick = ::close) { Text(stringResource(R.string.cancel)) }
            }
        },
        confirmButton = {
            when (state) {
                is TransferState.Restore -> TextButton(
                    enabled = state.records || state.settings, onClick = { transfer.restore(state) }
                ) {
                    Text("确认恢复")
                }
                TransferState.Export -> TextButton(onClick = {
                    transfer.dismiss()
                    chooseLocation()
                }) { Text(stringResource(R.string.choose_location)) }
                is TransferState.Preview -> TextButton(onClick = { transfer.merge(state) }) {
                    Text(stringResource(R.string.merge_records))
                }
                is TransferState.Result -> TextButton(onClick = ::close) { Text(stringResource(android.R.string.ok)) }
                TransferState.Busy -> Unit
            }
        }
    )
}

private val preferenceLabels = mapOf(
    "predictive_back" to "预测性返回", "pure_black" to "纯黑背景", "show_level" to "等级",
    "show_experience" to "经验值", "haptic_feedback" to "触感反馈", "dynamic_color" to "动态取色",
    "water_fill_hours" to "水球充满时间", "accent_rgb" to "主题色", "recent_accents" to "最近使用的颜色",
    "palette_style" to "配色风格", "palette_spec" to "配色规范", "theme_mode" to "主题模式"
)

@Composable
private fun RestoreOptions(state: TransferState.Restore, select: (TransferState.Restore) -> Unit) {
    @Composable fun option(label: String, checked: Boolean, change: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = change),
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked, null, Modifier.size(48.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        if (state.changed) Text("本机数据已变化，请重新确认。", color = MaterialTheme.colorScheme.error)
        option("合并记录", state.records) { select(state.copy(records = it)) }
        val count = if (state.records) state.added else 0
        Text("${state.range}，新增 $count 条，跳过 ${state.backup.records.size - count} 条。保留本机记录。")
        option("恢复偏好设置", state.settings) { select(state.copy(settings = it)) }
        if (state.settings) {
            val changes = preferenceLabels.filterKeys { state.local.settings[it] != state.backup.settings[it] }
            Text(if (changes.isEmpty()) "偏好设置相同。" else "将替换" + changes.map { (key, label) ->
                if (key in state.backup.settings) label else "$label（重置为默认）"
            }.joinToString("、") + "。")
        }
        Text("应用锁和自动备份计划保持不变。")
    }
}
