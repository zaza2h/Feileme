package com.hitgum.feileme.feature.statistics

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.ui.theme.LocalDisplaySettings
import java.time.Duration
import com.hitgum.feileme.ui.components.pageValue
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ranges = listOf(R.string.last_seven_days, R.string.last_thirty_days, R.string.last_twelve_months)
private val distributions = listOf(R.string.weekday_distribution, R.string.hour_distribution)

@Composable
internal fun StatisticsScreen(
    modifier: Modifier = Modifier,
    records: List<FeilemeRecord> = emptyList(),
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    cachedStats: Lazy<Statistics>? = null
) {
    val data = (cachedStats ?: remember(records, today, zone) { lazy { Statistics(records, today, zone) } })
        .pageValue(records.size)
    var range by rememberSaveable { mutableIntStateOf(0) }
    var distribution by rememberSaveable { mutableIntStateOf(0) }
    FeilemeScreen(stringResource(R.string.nav_statistics), modifier, itemSpacing = 28.dp) {
        if (data == null) {
            item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@FeilemeScreen
        }
        item("index") { ScoreCard(data) }
        item("trend") {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatsHeading(stringResource(R.string.record_trend), Modifier.padding(horizontal = 8.dp))
                    Choices(ranges, range) { range = it }
                    Crossfade(range, modifier = Modifier.padding(horizontal = 8.dp), label = "trend") { selected ->
                        val trend = remember(data, selected) { data.trend(selected) }
                        val monthly = selected == 2
                        val diff = trend.total - trend.previous
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.record_count, trend.total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Medium)
                            val period = if (monthly) {
                                stringResource(R.string.stats_last_year_period)
                            } else {
                                val dates = remember(trend, data.today) { trend.comparisonLabel(data.today) }
                                stringResource(R.string.stats_date_period, dates)
                            }
                            Caption(when {
                                diff > 0 -> stringResource(R.string.stats_more, period, diff)
                                diff < 0 -> stringResource(R.string.stats_less, period, -diff)
                                else -> stringResource(R.string.stats_equal, period)
                            })
                            if (trend.total == 0) {
                                Caption(stringResource(R.string.trend_empty, stringResource(ranges[selected])))
                            } else {
                                val labels = remember(trend) {
                                    val fmt = DateTimeFormatter.ofPattern(if (monthly) "yyyy年M月" else "M月d日")
                                    trend.counts.indices.map {
                                        fmt.format(if (monthly) trend.start.plusMonths(it.toLong()) else trend.start.plusDays(it.toLong()))
                                    }
                                }
                                Bars(trend.counts, labels)
                            }
                        }
                    }
                }
            }
        }
        if (data.recent.activeDays > 0) {
            item("recent") { RecentSummary(data.recent) }
        }
        item("gaps") { GapSection(data) }
        item("distribution") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsHeading(stringResource(R.string.record_distribution))
                Choices(distributions, distribution) { distribution = it }
                Crossfade(distribution, label = "distribution") { selected ->
                    when {
                        data.total == 0 -> Caption(stringResource(if (selected == 0) R.string.weekday_empty else R.string.hour_empty))
                        selected == 0 -> WeekBars(data.weekdays)
                        else -> Column {
                            if (data.excluded > 0) Caption(stringResource(R.string.entry_excluded, data.excluded))
                            if (data.excluded < data.total) {
                                Bars(data.hours, List(24) { stringResource(R.string.stats_hour, it) })
                            }
                        }
                    }
                }
            }
        }
        item("year") {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Box(Modifier.fillMaxWidth().padding(16.dp)) { YearMap(data) }
            }
        }
        item("totals") { LifetimeSection(data) }
    }
}

@Composable
internal fun StatsHeading(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Medium)
}

@Composable
private fun RecentSummary(recent: RecentActivity) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatsHeading(stringResource(R.string.recent_activity))
        val summary = if (recent.repeatDays > 0) {
            stringResource(R.string.recent_repeat_days, recent.activeDays, recent.repeatDays)
        } else {
            stringResource(R.string.recent_single_days, recent.activeDays)
        }
        Text(summary, style = MaterialTheme.typography.bodyLarge)
        recent.majority?.let { period ->
            Caption(stringResource(
                R.string.recent_peak,
                stringArrayResource(R.array.entry_periods)[period],
                recent.timed,
                recent.periods[period],
                stringArrayResource(R.array.entry_period_ranges)[period]
            ))
        }
    }
}

@Composable
private fun GapSection(data: Statistics) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatsHeading(stringResource(R.string.stats_gaps), Modifier.weight(1f))
            if (data.mean != null) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.stats_collapse else R.string.stats_show_all))
                    ExpandIcon(expanded)
                }
            }
        }
        if (data.mean == null) {
            Caption(stringResource(R.string.stats_gap_empty))
        } else {
            val average = duration(data.mean)
            val median = duration(data.median)
            val title = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
            val measurer = rememberTextMeasurer()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val spacing = 12.dp
                val density = LocalDensity.current
                val available = with(density) {
                    (constraints.maxWidth - spacing.roundToPx()) / 2 - 2 * gapPadding.roundToPx()
                }
                val sharedStyle = if (maxWidth / density.fontScale < 310.dp) null else {
                    listOf(title, title.copy(fontSize = 20.sp), title.copy(fontSize = 18.sp))
                        .firstOrNull { style ->
                            maxOf(measurer.measure(average, style).size.width,
                                measurer.measure(median, style).size.width) <= available
                        }
                }
                if (sharedStyle == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GapMetric(R.string.stats_average, average, title, Modifier.fillMaxWidth())
                        GapMetric(R.string.stats_median, median, title, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        GapMetric(R.string.stats_average, average, sharedStyle, Modifier.weight(1f))
                        GapMetric(R.string.stats_median, median, sharedStyle, Modifier.weight(1f))
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Metric(R.string.stats_max, duration(data.longest))
                    Metric(R.string.stats_min, duration(data.shortest))
                    Metric(R.string.stats_latest, duration(data.latest))
                    Caption(stringResource(R.string.stats_gap_note))
                }
            }
        }
    }
}

private val gapPadding = 16.dp

@Composable
private fun GapMetric(label: Int, value: String, style: TextStyle, modifier: Modifier) {
    Surface(modifier.semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(gapPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption(stringResource(label))
            Text(value, style = style)
        }
    }
}

@Composable
private fun ExpandIcon(expanded: Boolean) {
    Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null)
}

@Composable
private fun LifetimeSection(data: Statistics) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visibility = remember { MutableTransitionState(expanded) }
    visibility.targetState = expanded
    val requester = remember { BringIntoViewRequester() }
    var revealDetails by remember { mutableStateOf(false) }
    LaunchedEffect(visibility.currentState) {
        if (visibility.currentState && revealDetails) {
            requester.bringIntoView()
            revealDetails = false
        }
    }
    val state = stringResource(if (expanded) R.string.changelog_expanded else R.string.changelog_collapsed)
    Column(Modifier.bringIntoViewRequester(requester)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button) {
                    expanded = !expanded
                    revealDetails = expanded
                }
                .semantics { stateDescription = state },
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatsHeading(stringResource(R.string.all_time), Modifier.weight(1f))
            ExpandIcon(expanded)
        }
        AnimatedVisibility(visibleState = visibility) {
            Column {
                Metric(R.string.stats_days, stringResource(R.string.stats_day_count, data.days.size))
                Metric(R.string.stats_first, data.first?.toString() ?: "—")
            }
        }
    }
}

@Composable
private fun ScoreCard(data: Statistics) {
    val display = LocalDisplaySettings.current
    var dialog by rememberSaveable { mutableIntStateOf(0) }
    val scores = data.scores
    val delta = scores.last() - scores[scores.lastIndex - 1]
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val score = stringResource(R.string.record_index_value, scores.last() / 10.0)
    val comparison = when {
        data.historyDays == 0 -> stringResource(R.string.stats_empty)
        delta == 0 -> stringResource(R.string.stats_same)
        else -> stringResource(R.string.stats_delta, delta / 10.0)
    }
    val history = stringResource(R.string.stats_history)
    Surface(shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.clip(MaterialTheme.shapes.large).clickable(onClickLabel = history) { dialog = 1 }
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.record_index), Modifier.weight(1f).semantics { heading() },
                        style = type.titleMedium)
                    IconButton(onClick = { dialog = 2 }) {
                        Icon(Icons.Rounded.Info, stringResource(R.string.stats_index_info), Modifier.size(20.dp))
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stacked = maxWidth / LocalDensity.current.fontScale < 245.dp || score.length > 6
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(score, style = type.displaySmall)
                            Text(comparison, style = type.bodyMedium)
                            ScoreLine(scores, Modifier.fillMaxWidth().height(60.dp))
                            Text(stringResource(R.string.stats_recent_score), style = type.labelMedium)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(score, style = if (score.length > 5) type.displaySmall else type.displayMedium,
                                    fontWeight = FontWeight.Medium)
                                Text(comparison, style = type.bodyMedium)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ScoreLine(scores, Modifier.fillMaxWidth().height(56.dp))
                                Text(stringResource(R.string.stats_recent_score), style = type.labelMedium)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.onPrimaryContainer.copy(alpha = .18f))
            Overview(data)
            if (display.showLevel || display.showExperience) {
                HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.onPrimaryContainer.copy(alpha = .18f))
                RealmRow(data.progression) { dialog = 3 }
            }
        }
    }
    if (dialog == 3) {
        if (display.showLevel || display.showExperience) RealmDialog(data.progression) { dialog = 0 }
    } else if (dialog != 0) {
        val info = dialog == 2
        FeilemeAlertDialog(onDismissRequest = { dialog = 0 },
            title = { Text(stringResource(if (info) R.string.stats_index_info else R.string.stats_history)) },
            text = {
                when {
                    info -> Text(stringResource(R.string.record_index_description) + "\n\n" + stringResource(R.string.stats_index_scope))
                    data.historyDays == 0 -> Text(stringResource(R.string.stats_empty))
                    else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(data.historyDays) { offset ->
                            ValueRow(data.today.minusDays(offset.toLong()).toString(),
                                stringResource(R.string.record_index_value, data.indexAt(offset) / 10.0))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = 0 }) { Text(stringResource(R.string.stats_done)) } })
    }
}

@Composable
private fun Overview(data: Statistics) {
    val values = listOf(R.string.current_week to data.week, R.string.stats_month to data.month,
        R.string.total_records to data.total)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
        if (maxWidth / LocalDensity.current.fontScale < 250.dp || data.total >= 100000) {
            Column { values.forEach { (label, count) -> Metric(label, stringResource(R.string.record_count, count)) } }
        } else {
            Row(Modifier.fillMaxWidth()) {
                values.forEach { (label, count) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.record_count, count), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(labels: List<Int>, selected: Int, select: (Int) -> Unit) {
    val titles = labels.map { stringResource(it) }
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val gap = 8.dp
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val density = LocalDensity.current
        // Material3 1.4 adds 8.dp on each side of both the chip and its label.
        val widths = titles.map {
            measurer.measure(it, style, softWrap = false).size.width + with(density) { 4 * 8.dp.roundToPx() }
        }
        // Choose rows independently of selection, with space for the original 24.dp check.
        val available = constraints.maxWidth - with(density) { 24.dp.roundToPx() }
        val normalGap = with(density) { gap.roundToPx() }
        val compactGap = with(density) { 4.dp.roundToPx() }
        val perRow = (titles.size downTo 1).firstOrNull { count ->
            widths.take(count).sum() + compactGap * (count - 1) <= available
        } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            titles.indices.chunked(perRow).forEach { indices ->
                val fits = indices.sumOf { widths[it] } + normalGap * indices.lastIndex <= available
                // Let entering and exiting checks overlap in time without reflowing the row.
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (fits) gap else 4.dp)) {
                    indices.forEach { index ->
                        val active = index == selected
                        FilterChip(
                            selected = active, onClick = { select(index) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            leadingIcon = if (active) { { Icon(Icons.Rounded.Check, null) } } else null,
                            label = { Text(titles[index]) }
                        )
                    }
                }
            }
        }
    }
}

internal fun Trend.comparisonLabel(today: LocalDate): String {
    val first = comparison.start
    val last = comparison.endInclusive
    fun date(day: LocalDate, year: Boolean) =
        (if (year) "${day.year}年" else "") + "${day.monthValue}月${day.dayOfMonth}日"
    return "${date(first, first.year != today.year)}–${date(last, last.year != first.year)}"
}

@Composable
internal fun Caption(value: String) {
    Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Metric(label: Int, value: String) = ValueRow(stringResource(label), value)

@Composable
internal fun ValueRow(label: String, value: String) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(end = 8.dp))
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun duration(gap: Duration?): String {
    val minutes = gap?.toMinutes() ?: return "—"
    return when {
        minutes >= 1440 -> stringResource(R.string.record_duration_days, minutes / 1440, minutes / 60 % 24)
        minutes >= 60 -> stringResource(R.string.record_duration_hours, minutes / 60, minutes % 60)
        minutes > 0 -> stringResource(R.string.record_duration_minutes, minutes)
        else -> stringResource(R.string.record_under_minute)
    }
}

@Preview(name = "统计", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "统计（深色大字号）", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun StatisticsPreview() {
    val today = LocalDate.now()
    FeilemeTheme(dynamicColor = false) {
        StatisticsScreen(records = List(32) {
            FeilemeRecord(it.toLong(), today.minusDays((it * it / 3).toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant())
        })
    }
}
