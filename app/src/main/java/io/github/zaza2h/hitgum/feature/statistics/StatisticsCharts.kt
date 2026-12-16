package io.github.zaza2h.hitgum.feature.statistics

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import java.time.LocalDate

@Composable
internal fun ScoreLine(scores: List<Int>, modifier: Modifier) {
    val color = LocalContentColor.current
    val low = scores.min()
    val high = scores.max()
    val summary = stringResource(R.string.stats_index_range, low / 10.0, high / 10.0)
    Canvas(modifier.padding(5.dp).semantics { contentDescription = summary }) {
        val path = Path()
        scores.forEachIndexed { i, score ->
            val x = size.width * i / scores.lastIndex
            val y = if (low == high) center.y else size.height * (high - score) / (high - low)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (i == scores.lastIndex) drawCircle(color, 3.dp.toPx(), Offset(x, y))
        }
        drawPath(path, color, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun Stepper(
    label: String, back: Boolean, next: Boolean,
    backLabel: Int = R.string.stats_before, nextLabel: Int = R.string.stats_after,
    step: (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ step(-1) }, enabled = back) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(backLabel))
        }
        Text(label, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
        IconButton({ step(1) }, enabled = next) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(nextLabel))
        }
    }
}

@Composable
internal fun Bars(counts: List<Int>, labels: List<String>) {
    var selected by rememberSaveable(counts.size) { mutableIntStateOf(counts.indexOfLast { it > 0 }.coerceAtLeast(0)) }
    val peak = counts.max().coerceAtLeast(1)
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column {
        Stepper(stringResource(R.string.stats_point, labels[selected], counts[selected]),
            selected > 0, selected < counts.lastIndex) { selected += it }
        Canvas(Modifier.fillMaxWidth().height(148.dp).padding(vertical = 5.dp).pointerInput(counts.size) {
            detectTapGestures { selected = (it.x / size.width * counts.size).toInt().coerceIn(counts.indices) }
        }) {
            val step = size.width / counts.size
            for (i in 0..2) {
                val y = size.height * i / 2
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            counts.forEachIndexed { i, n ->
                val width = minOf(step * .64f, 34.dp.toPx())
                val height = size.height * n / peak
                val x = step * (i + .5f)
                if (n > 0) drawRoundRect(if (selected == i) color else color.copy(alpha = .48f),
                    Offset(x - width / 2, size.height - height), Size(width, height), CornerRadius(width / 3))
                if (selected == i) drawCircle(color, 3.dp.toPx(), Offset(x, size.height - height - 6.dp.toPx()))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (counts.size == 7 && LocalDensity.current.fontScale <= 1.2f) {
            Row(Modifier.fillMaxWidth()) {
                labels.forEachIndexed { index, label ->
                    Text(label.substringAfter("月"), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index == selected) color else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Caption(labels.first().substringBefore("–"))
                Caption(labels.last().substringAfter("–"))
            }
        }
    }
}

@Composable
internal fun WeekBars(counts: List<Int>) {
    val names = stringArrayResource(R.array.calendar_weekdays)
    val peak = counts.max().coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        counts.forEachIndexed { i, n ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Caption(stringResource(R.string.stats_weekday, names[i]))
                Box(Modifier.weight(1f).height(10.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / peak).background(MaterialTheme.colorScheme.primary, CircleShape))
                }
                Text(stringResource(R.string.record_count, n), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.widthIn(min = 52.dp), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
internal fun YearMap(data: Statistics, snackbar: SnackbarHostState) {
    var requested by rememberSaveable(data.today.year) { mutableIntStateOf(data.today.year) }
    val year = requested.coerceIn(data.first?.year ?: data.today.year, data.today.year)
    val start = LocalDate.of(year, 1, 1)
    val days = remember(data, year) { data.days.filterKeys { it.year == year }.toSortedMap(reverseOrder()).toList() }
    var details by rememberSaveable { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    val blank = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatsHeading(stringResource(R.string.stats_year_map))
        val message = stringResource(R.string.stats_first_year, year)
        val scope = key(year, data.first) { rememberCoroutineScope() }
        var hintJob by remember(year, data.first) { mutableStateOf<Job?>(null) }
        Stepper(stringResource(R.string.stats_year, year), true,
            year < data.today.year, R.string.previous_year, R.string.next_year) { direction ->
            if (direction < 0 && year == (data.first?.year ?: year)) {
                if (hintJob?.isActive != true) {
                    hintJob = scope.launch {
                        snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
                    }
                }
            } else {
                requested = year + direction
            }
        }
        val summary = stringResource(R.string.stats_year_summary, days.size, days.sumOf { it.second })
        Caption(if (days.isEmpty()) stringResource(R.string.stats_no_year) else summary)
        val offset = start.dayOfWeek.value - 1
        val columns = (offset + start.lengthOfYear() + 6) / 7
        Canvas(Modifier.fillMaxWidth().aspectRatio(columns / 7f)) {
            val cell = size.width / columns
            for (k in 0 until columns * 7) {
                val date = start.plusDays((k - offset).toLong())
                val fill = when {
                    date.year != year || date > data.today -> blank.copy(alpha = .45f)
                    else -> when (data.days[date]) {
                        null, 0 -> blank
                        1 -> color.copy(alpha = .4f)
                        2 -> color.copy(alpha = .7f)
                        else -> color
                    }
                }
                drawRoundRect(fill,
                    Offset(cell * (k / 7), cell * (k % 7)), Size(cell * .84f, cell * .84f), CornerRadius(cell * .18f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Caption(stringResource(R.string.stats_year_start))
            Caption(stringResource(R.string.stats_year_end))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0f, .4f, .7f, 1f).forEachIndexed { i, alpha ->
                    Box(Modifier.size(12.dp).background(if (i == 0) blank else color.copy(alpha = alpha), MaterialTheme.shapes.extraSmall))
                    Caption(if (i == 3) "3+" else i.toString())
                }
            }
            TextButton({ details = true }, enabled = days.isNotEmpty()) { Text(stringResource(R.string.stats_details)) }
        }
    }
    if (details) {
        AlertDialog(onDismissRequest = { details = false },
            title = { Text(stringResource(R.string.stats_year, year)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(days) { (day, count) -> ValueRow(day.toString(), stringResource(R.string.record_count, count)) }
                }
            },
            confirmButton = { TextButton({ details = false }) { Text(stringResource(R.string.stats_done)) } })
    }
}
