package com.hitgum.feileme.feature.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.TimePrecision
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun FeilemeRecord.timeLabel(zone: ZoneId): String {
    val local = local(zone)
    return when (precision) {
        TimePrecision.EXACT -> local.format(DateTimeFormatter.ofPattern("HH:mm"))
        TimePrecision.HOUR -> stringResource(R.string.entry_approx, local.hour)
        TimePrecision.PERIOD -> stringArrayResource(R.array.entry_periods)[local.hour / 6]
        TimePrecision.UNKNOWN -> stringResource(R.string.entry_unknown)
    }
}

internal class RecordTimeContent(
    val title: @Composable () -> Unit,
    val text: @Composable () -> Unit,
    val confirmButton: @Composable () -> Unit
)

@Composable
internal fun recordTimeContent(
    index: Int, entry: FeilemeRecord, zone: ZoneId, clock: Clock,
    confirm: (FeilemeRecord) -> Unit
): RecordTimeContent {
    val local = entry.local(zone)
    var mode by rememberSaveable { mutableStateOf(entry.precision) }
    var hour by rememberSaveable {
        mutableStateOf(if (entry.exact || entry.precision == TimePrecision.HOUR) local.hour.toString() else "")
    }
    var minute by rememberSaveable { mutableStateOf(if (entry.exact) "%02d".format(java.util.Locale.ROOT, local.minute) else "") }
    var period by rememberSaveable { mutableIntStateOf(if (entry.precision == TimePrecision.PERIOD) local.hour / 6 else -1) }
    val h = when (mode) {
        TimePrecision.UNKNOWN -> 0
        TimePrecision.PERIOD -> period * 6
        else -> hour.toIntOrNull() ?: -1
    }
    val m = if (mode == TimePrecision.EXACT) minute.toIntOrNull() ?: -1 else 0
    val complete = h in 0..23 && m in 0..59
    val unchanged = mode == entry.precision && h == local.hour && m == local.minute
    val candidate = when {
        !complete -> null
        unchanged -> entry
        else -> FeilemeRecord.entry(entry.id, entry.type, local.toLocalDate(), zone, clock.instant(), mode, h, m)
            ?.copy(durationMs = entry.durationMs)
    }
    return RecordTimeContent(
        title = { Text(stringResource(R.string.entry_time_title, index + 1)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Column(Modifier.selectableGroup()) {
                    for (precision in TimePrecision.entries) {
                        val label = when (precision) {
                            TimePrecision.EXACT -> R.string.entry_exact
                            TimePrecision.HOUR -> R.string.entry_hour
                            TimePrecision.PERIOD -> R.string.entry_period
                            TimePrecision.UNKNOWN -> R.string.entry_unknown
                        }
                        TimeChoice(stringResource(label), mode == precision) { mode = precision }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                when (mode) {
                    TimePrecision.EXACT, TimePrecision.HOUR -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TimeField(hour, R.string.entry_hour_label, Modifier.weight(1f)) { hour = it }
                            if (mode == TimePrecision.EXACT) {
                                TimeField(minute, R.string.entry_minute_label, Modifier.weight(1f)) { minute = it }
                            }
                        }
                        if (mode == TimePrecision.HOUR) Help(R.string.entry_hour_help)
                    }
                    TimePrecision.PERIOD -> {
                        val labels = stringArrayResource(R.array.entry_periods)
                        val ranges = stringArrayResource(R.array.entry_period_ranges)
                        Column(Modifier.selectableGroup()) {
                            labels.forEachIndexed { i, name ->
                                TimeChoice("$name  ${ranges[i]}", period == i) { period = i }
                            }
                        }
                        Help(R.string.entry_period_help)
                    }
                    TimePrecision.UNKNOWN -> Help(R.string.entry_unknown_help)
                }
                val error = when {
                    complete && candidate == null -> R.string.entry_future
                    mode in listOf(TimePrecision.HOUR, TimePrecision.EXACT) &&
                        (h > 23 || m > 59) -> R.string.entry_invalid
                    else -> null
                }
                if (error != null) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = { candidate?.let(confirm) }, enabled = candidate != null) {
                Text(stringResource(R.string.entry_time_confirm))
            }
        }
    )
}

@Composable
private fun Help(label: Int) {
    Text(stringResource(label), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun TimeChoice(label: String, selected: Boolean, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clip(MaterialTheme.shapes.medium)
        .selectable(selected, role = Role.RadioButton, onClick = choose).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadioButton(selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TimeField(value: String, label: Int, modifier: Modifier, update: (String) -> Unit) {
    OutlinedTextField(
        value, { if (it.length <= 2 && it.all { digit -> digit in '0'..'9' }) update(it) },
        modifier, label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}
