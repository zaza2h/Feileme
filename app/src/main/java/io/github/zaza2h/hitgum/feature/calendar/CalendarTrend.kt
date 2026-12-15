package io.github.zaza2h.hitgum.feature.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.RecordType
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
internal fun CalendarTrend(
    view: CalendarView,
    pager: PagerState,
    today: LocalDate,
    daily: Map<LocalDate, Map<RecordType, Int>>,
    filter: RecordType?,
    onFilter: (RecordType?) -> Unit
) {
    val counts = remember(daily) {
        RecordType.entries.associateWith { type -> daily.mapValues { it.value[type] ?: 0 } }
    }
    val weekly = view == CalendarView.Week
    val current = view.pageOf(today)
    val scope = rememberCoroutineScope()
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page) } }
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.shapes.extraLarge).padding(vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val start = view.start(pager.currentPage)
            val end = start.plusDays(6)
            val year = if (weekly && start.year != end.year) stringResource(R.string.trend_year_range, start.year, end.year)
                else stringResource(R.string.calendar_year, start.year)
            Text(year, Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
                style = if (weekly) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
            if (pager.currentPage != current) {
                TextButton(onClick = { go(current) }) {
                    Text(stringResource(if (weekly) R.string.current_week else R.string.current_year))
                }
            }
            IconButton(onClick = { go(pager.currentPage - 1) }, enabled = pager.currentPage > 0) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    stringResource(if (weekly) R.string.previous_week else R.string.previous_year))
            }
            IconButton(onClick = { go(pager.currentPage + 1) }, enabled = pager.currentPage < pager.pageCount - 1) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    stringResource(if (weekly) R.string.next_week else R.string.next_year))
            }
        }
        HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
            val start = view.start(page)
            val values = remember(view, start, today, counts) {
                counts.mapValues { trendValues(view, start, today, it.value) }
            }
            val pageSemantics = if (page == pager.currentPage) Modifier else Modifier.clearAndSetSemantics {}
            Box(pageSemantics) { TrendPage(start, weekly, values, filter, onFilter) }
        }
    }
}

@Composable
private fun TrendPage(
    start: LocalDate,
    weekly: Boolean,
    data: Map<RecordType, List<Int?>>,
    filter: RecordType?,
    onFilter: (RecordType?) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val series = listOf(
        TrendSeries(RecordType.MASTURBATION, stringResource(R.string.masturbation),
            R.drawable.ic_drop, colors.primary, data.getValue(RecordType.MASTURBATION)),
        TrendSeries(RecordType.NOCTURNAL_EMISSION, stringResource(R.string.nocturnal_emission),
            R.drawable.ic_moon, colors.tertiary, data.getValue(RecordType.NOCTURNAL_EMISSION))
    )
    val visible = series.filter { filter == null || it.type == filter }
    val summary = series.first { it.type == (filter ?: RecordType.MASTURBATION) }
    val values = summary.values
    val end = start.plusDays(6)
    val weekdays = stringArrayResource(R.array.calendar_weekdays)
    val labels = values.indices.map { i ->
        if (weekly) {
            val day = start.plusDays(i.toLong())
            stringResource(R.string.trend_day, day.monthValue, day.dayOfMonth, weekdays[i])
        } else stringResource(R.string.calendar_month, i + 1)
    }
    val total = values.filterNotNull().sum()
    var selected by remember(start, weekly) { mutableIntStateOf(-1) }
    val selectedValue = values.getOrNull(selected)
    val detail = when {
        selectedValue != null -> labels[selected]
        values.first() == null -> stringResource(R.string.trend_future)
        else -> stringResource(if (weekly) R.string.trend_week_total else R.string.trend_year_total, summary.label)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        if (weekly) {
            Text(stringResource(R.string.trend_week_range, start.monthValue, start.dayOfMonth,
                end.monthValue, end.dayOfMonth), style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(16.dp))
        Text(if (values.first() == null) "—" else stringResource(R.string.record_count, selectedValue ?: total),
            style = MaterialTheme.typography.headlineLarge, color = summary.color)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter == null, onClick = { onFilter(null) },
                label = { Text(stringResource(R.string.trend_all)) })
            for (line in series) {
                val count = line.values.getOrNull(selected) ?: line.values.filterNotNull().sum()
                FilterChip(
                    selected = filter == line.type,
                    onClick = { onFilter(if (filter == line.type) null else line.type) },
                    leadingIcon = { Icon(painterResource(line.icon), null, Modifier.size(18.dp), tint = line.color) },
                    label = {
                        Text(line.label)
                        if (values.first() != null) Text(" $count")
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val description = values.mapIndexedNotNull { i, value ->
            value?.let {
                var text = labels[i]
                for (line in visible) {
                    text = stringResource(R.string.calendar_record_count, text, line.label, line.values[i] ?: 0)
                }
                text
            }
        }.joinToString("，")
        TrendPlot(visible, weekly, weekdays, selected, description) { selected = if (selected == it) -1 else it }
    }
}

private data class TrendSeries(
    val type: RecordType, val label: String, val icon: Int, val color: Color, val values: List<Int?>
)

@Composable
private fun TrendPlot(
    series: List<TrendSeries>,
    weekly: Boolean,
    weekdays: Array<String>,
    selected: Int,
    description: String,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val select by rememberUpdatedState(onSelect)
    val values = series.first().values
    val elapsed = values.count { it != null }
    val peak = series.maxOf { it.values.filterNotNull().maxOrNull() ?: 0 }
    val step = ((peak + 3) / 4).coerceAtLeast(1)
    val axisStyle = MaterialTheme.typography.labelSmall
    val margin = with(LocalDensity.current) { axisStyle.lineHeight.toDp() / 2 }
    val height = 180.dp
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        Column(Modifier.height(height + margin * 2).padding(end = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
            for (tick in 4 downTo 0) Text((tick * step).toString(), style = axisStyle, color = colors.onSurfaceVariant)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val sparse = maxWidth / values.size < 18.dp * LocalDensity.current.fontScale
            Column {
                Canvas(Modifier.fillMaxWidth().padding(vertical = margin).height(height)
                    .pointerInput(elapsed, values.size) {
                        detectTapGestures { pos ->
                            val i = (pos.x / size.width * values.size).toInt()
                            if (i in 0 until elapsed) select(i)
                        }
                    }) {
                    val cell = size.width / values.size
                    val baseline = size.height
                    for (tick in 0..4) {
                        val y = baseline * tick / 4f
                        drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(), alpha = .58f)
                    }
                    for (line in series) {
                        val night = line.type == RecordType.NOCTURNAL_EMISSION
                        val coords = line.values.filterNotNull().mapIndexed { i, count ->
                            Offset((i + .5f) * cell, baseline * (1f - count / (4f * step)))
                        }
                        if (coords.isEmpty()) continue
                        val path = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            coords.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        if (series.size == 1) {
                            val fill = Path().apply {
                                addPath(path)
                                lineTo(coords.last().x, baseline)
                                lineTo(coords.first().x, baseline)
                                close()
                            }
                            drawPath(fill, Brush.verticalGradient(listOf(line.color.copy(alpha = .14f),
                                line.color.copy(alpha = 0f))))
                        }
                        val dash = if (night) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())) else null
                        drawPath(path, line.color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round,
                            join = StrokeJoin.Round, pathEffect = dash))
                        coords.forEachIndexed { i, point ->
                            if (i == selected) drawCircle(line.color.copy(alpha = .18f), 9.dp.toPx(), point)
                            val radius = if (i == selected) 5.dp.toPx() else 3.5.dp.toPx()
                            if (night) {
                                drawCircle(line.color, radius - 1.dp.toPx(), point)
                            } else {
                                drawCircle(line.color, radius + 1.dp.toPx(), point)
                                drawCircle(colors.surfaceContainerLow, radius - .5.dp.toPx(), point)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    values.indices.forEach { i ->
                        val label = when {
                            sparse && i % 2 != 0 -> ""
                            weekly -> weekdays[i]
                            else -> (i + 1).toString()
                        }
                        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, style = axisStyle,
                            color = if (selected == i) colors.primary else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
