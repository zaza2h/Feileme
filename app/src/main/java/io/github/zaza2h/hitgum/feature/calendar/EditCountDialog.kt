package io.github.zaza2h.hitgum.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.RecordType
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.TimePrecision
import java.time.Clock
import java.time.ZoneId
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
internal fun EditCountDialog(
    type: RecordType, date: LocalDate, today: LocalDate, original: List<DaymarkRecord>, enabled: Boolean,
    onDismiss: () -> Unit, zone: ZoneId = ZoneId.systemDefault(), clock: Clock = Clock.system(zone),
    onSave: (List<DaymarkRecord>) -> Unit
) {
    var entries by rememberSaveable(type, date, original) { mutableStateOf(ArrayList(original)) }
    var editing by rememberSaveable(type, date, original) { mutableIntStateOf(-1) }
    val count = entries.size
    val delta = count - original.size
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    if (editing in entries.indices) {
        RecordTimeDialog(editing, entries[editing], zone, clock, dismiss = { editing = -1 }) { replacement ->
            entries = ArrayList(entries).apply { set(editing, replacement) }
            editing = -1
        }
        return
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RecordIcon(type)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.edit_record_count, recordLabel(type)),
                    Modifier.semantics { heading() }, style = typography.headlineSmall,
                    color = colors.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (date == today) stringResource(R.string.edit_date_today, date.monthValue, date.dayOfMonth)
                    else stringResource(R.string.edit_date_other, date.year, date.monthValue, date.dayOfMonth),
                    style = typography.bodyMedium, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Row(Modifier.widthIn(max = 248.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StepButton(increase = false, enabled = count > 0) {
                        if (entries.isNotEmpty()) entries = ArrayList(entries).apply { removeAt(lastIndex) }
                    }
                    val spoken = stringResource(R.string.record_count, count)
                    BoxWithConstraints(
                        Modifier.weight(1f).clipToBounds().clearAndSetSemantics {
                            contentDescription = spoken
                            liveRegion = LiveRegionMode.Polite
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        AnimatedContent(
                            targetState = count,
                            transitionSpec = {
                                val direction = if (targetState > initialState) 1 else -1
                                slideInVertically(tween(160)) { direction * it } togetherWith
                                    slideOutVertically(tween(160)) { -direction * it }
                            },
                            label = "Record count"
                        ) { value ->
                            val digits = value.toString()
                            val font = with(density) {
                                minOf(36.sp.toDp(), maxWidth / (digits.length * .65f)).toSp()
                            }
                            Text(digits, style = typography.displaySmall, fontSize = font,
                                color = colors.onSurface, maxLines = 1)
                        }
                    }
                    StepButton(increase = true, enabled = enabled) {
                        val entry = DaymarkRecord.entry(0, type, date, zone, clock.instant(), TimePrecision.UNKNOWN)
                        if (entry != null) {
                            entries = ArrayList(entries).apply { add(entry) }
                            scope.launch { list.scrollToItem(entries.lastIndex.coerceAtLeast(0)) }
                        }
                    }
                }
                Text(stringResource(R.string.record_unit), style = typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                val hint = when {
                    delta < 0 -> stringResource(R.string.record_decrease_hint, -delta)
                    delta > 0 -> stringResource(R.string.record_increase_hint, delta)
                    entries != original -> stringResource(R.string.entry_changed)
                    else -> ""
                }
                Box(Modifier.height(with(LocalDensity.current) { typography.bodyMedium.lineHeight.toDp() + 4.dp }),
                    contentAlignment = Alignment.Center) {
                    Text(hint, style = typography.bodyMedium, maxLines = 1,
                        color = if (delta < 0) colors.error else colors.primary)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(stringResource(R.string.entry_time), Modifier.fillMaxWidth(), style = typography.titleSmall)
                // Keep the +/- controls still while adding or removing several entries.
                LazyColumn(Modifier.fillMaxWidth().height(if (original.size < 2) 104.dp else 156.dp), state = list) {
                    if (entries.isEmpty()) item {
                        Text(stringResource(R.string.entry_empty), Modifier.padding(vertical = 12.dp))
                    }
                    itemsIndexed(entries) { index, entry ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .clickable(enabled = enabled, role = Role.Button) { editing = index }
                            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.entry_number, index + 1), Modifier.weight(1f))
                            Text(entry.timeLabel(zone), style = typography.labelLarge, color = colors.primary)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                                Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = {
            Button(enabled = enabled && entries != original, onClick = { onSave(entries) }) {
                Text(stringResource(R.string.record_save))
            }
        }
    )
}

@Composable
private fun StepButton(increase: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (increase) R.string.increase_record else R.string.decrease_record)
    FilledTonalIconButton(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }
    ) {
        val tint = LocalContentColor.current
        Canvas(Modifier.size(24.dp)) {
            val half = Offset(7.dp.toPx(), 0f)
            drawLine(tint, center - half, center + half, 2.dp.toPx(), StrokeCap.Round)
            if (increase) {
                val vertical = Offset(0f, half.x)
                drawLine(tint, center - vertical, center + vertical, 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
