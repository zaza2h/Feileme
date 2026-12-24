package com.hitgum.feileme.feature.calendar

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import com.hitgum.feileme.ui.components.LocalHaptics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.hitgum.feileme.ui.components.StepNumber
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.StepButton
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.TimePrecision
import java.time.Clock
import java.time.ZoneId
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
internal fun EditCountDialog(
    type: RecordType, date: LocalDate, today: LocalDate, original: List<FeilemeRecord>, enabled: Boolean,
    onDismiss: () -> Unit, zone: ZoneId = ZoneId.systemDefault(), clock: Clock = Clock.system(zone),
    onSave: (List<FeilemeRecord>) -> Unit
) {
    val haptics = LocalHaptics.current
    var entries by rememberSaveable(type, date, original) { mutableStateOf(ArrayList(original)) }
    var editing by rememberSaveable(type, date, original) { mutableIntStateOf(-1) }
    var pendingDelete by rememberSaveable(type, date, original) { mutableIntStateOf(-1) }
    val confirming = pendingDelete in entries.indices
    val cancelOrDismiss: () -> Unit = {
        when {
            editing in entries.indices -> editing = -1
            confirming -> pendingDelete = -1
            else -> onDismiss()
        }
    }
    val count = entries.size
    val delta = count - original.size
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun removeEntry(index: Int) {
        if (index !in entries.indices) return
        pendingDelete = -1
        entries = ArrayList(entries).apply { removeAt(index) }
        haptics.tick()
    }
    // Keep one window and its blur layer alive while switching between the two editors.
    val timeEditor = if (editing in entries.indices) {
        recordTimeContent(editing, entries[editing], zone, clock) { replacement ->
            entries = ArrayList(entries).apply { set(editing, replacement) }
            editing = -1
        }
    } else null
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    FeilemeAlertDialog(
        onDismissRequest = cancelOrDismiss,
        title = timeEditor?.title,
        text = timeEditor?.text ?: {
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
                    StepButton(increase = false, enabled = enabled && !confirming && count > 0, label = stringResource(R.string.decrease_record)) {
                        removeEntry(entries.lastIndex)
                    }
                    val spoken = stringResource(R.string.record_count, count)
                    StepNumber(count, Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                    })
                    StepButton(increase = true, enabled = enabled && !confirming, label = stringResource(R.string.increase_record)) {
                        val entry = FeilemeRecord.entry(0, type, date, zone, clock.instant(), TimePrecision.UNKNOWN)
                        if (entry != null) {
                            entries = ArrayList(entries).apply { add(entry) }
                            haptics.tick()
                            scope.launch { list.scrollToItem(entries.lastIndex.coerceAtLeast(0)) }
                        }
                    }
                }
                Text(stringResource(R.string.record_unit), style = typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                val hint = when {
                    confirming -> stringResource(R.string.entry_confirm_delete, pendingDelete + 1)
                    delta < 0 -> stringResource(R.string.record_decrease_hint, -delta)
                    delta > 0 -> stringResource(R.string.record_increase_hint, delta)
                    entries != original -> stringResource(R.string.entry_changed)
                    else -> ""
                }
                Box(Modifier.heightIn(min = with(LocalDensity.current) { typography.bodyMedium.lineHeight.toDp() + 4.dp }),
                    contentAlignment = Alignment.Center) {
                    Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = typography.bodyMedium, textAlign = TextAlign.Center,
                        color = if (confirming || delta < 0) colors.error else colors.primary)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(stringResource(R.string.entry_time), Modifier.fillMaxWidth(), style = typography.titleSmall)
                // Keep the +/- controls still while adding or removing several entries.
                LazyColumn(Modifier.fillMaxWidth().height(if (original.size < 2) 104.dp else 156.dp), state = list) {
                    if (entries.isEmpty()) item {
                        Text(stringResource(R.string.entry_empty), Modifier.padding(vertical = 12.dp))
                    }
                    itemsIndexed(entries) { index, entry ->
                        val marked = index == pendingDelete
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .deletionRipple(marked)
                            .semantics { selected = marked }
                            .combinedClickable(
                                enabled = enabled,
                                role = Role.Button,
                                onLongClickLabel = stringResource(R.string.entry_select_delete),
                                hapticFeedbackEnabled = false,
                                onLongClick = {
                                    pendingDelete = index
                                    haptics.tick()
                                },
                                onClick = {
                                    pendingDelete = -1
                                    if (!marked) editing = index
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.entry_number, index + 1), Modifier.weight(1f),
                                color = if (marked) colors.onErrorContainer else LocalContentColor.current)
                            Text(entry.timeLabel(zone), style = typography.labelLarge,
                                color = if (marked) colors.onErrorContainer else colors.primary)
                            if (marked) Spacer(Modifier.width(20.dp))
                            else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                                Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = cancelOrDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = timeEditor?.confirmButton ?: {
            if (confirming) {
                Button(enabled = enabled, onClick = { removeEntry(pendingDelete) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)) {
                    Text(stringResource(R.string.record_delete))
                }
            } else {
                Button(enabled = enabled && entries != original, onClick = { onSave(entries) }) {
                    Text(stringResource(R.string.record_save))
                }
            }
        }
    )
}

@Composable
private fun Modifier.deletionRipple(marked: Boolean): Modifier {
    var touch by remember { mutableStateOf<Offset?>(null) }
    // Observe the down event without taking over scrolling or long-press detection.
    val row = pointerInput(Unit) {
        awaitEachGesture {
            touch = awaitFirstDown(requireUnconsumed = false).position
        }
    }
    if (!marked) return row

    val origin = remember { touch }
    val progress = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.errorContainer
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }
    return row.drawBehind {
        val point = origin ?: center
        val dx = maxOf(point.x, size.width - point.x)
        val dy = maxOf(point.y, size.height - point.y)
        drawCircle(color, Offset(dx, dy).getDistance() * progress.value, point)
    }
}
