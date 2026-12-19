package io.github.zaza2h.hitgum.feature.statistics

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.recordIndexBands
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.components.SectionHeading
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.time.LocalDate
import java.time.ZoneId

private val TrendRanges = listOf(R.string.last_seven_days, R.string.last_thirty_days, R.string.last_twelve_months)
private val DistributionOptions = listOf(R.string.weekday_distribution, R.string.hour_distribution)

@Composable
internal fun StatisticsScreen(
    modifier: Modifier = Modifier,
    records: List<DaymarkRecord> = emptyList(),
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
) {
    var selectedRange by rememberSaveable { mutableIntStateOf(0) }
    var selectedDistribution by rememberSaveable { mutableIntStateOf(0) }
    val times = remember(records, zone) { records.map { it.time.atZone(zone) } }
    val dates = remember(times) { times.map { it.toLocalDate() } }
    val bands = remember(dates, today) { recordIndexBands(dates, today) }
    val index = bands.sumOf { it.scoreTenths } / 10.0
    val weekCount = dates.count { it in today.minusDays(6)..today }
    val trendStart = when (selectedRange) {
        0 -> today.minusDays(6)
        1 -> today.minusDays(29)
        else -> today.minusMonths(12).plusDays(1)
    }
    val trendCount = dates.count { it in trendStart..today }

    DaymarkScreen(stringResource(R.string.nav_statistics), modifier) {
        item(key = "record-index", contentType = "summary") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.record_index))
                    Text(stringResource(R.string.record_index_value, index), style = MaterialTheme.typography.displaySmall)
                    Text(
                        stringResource(R.string.record_index_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item(key = "index-timeline", contentType = "breakdown") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeading(stringResource(R.string.record_index_timeline))
                if (bands.isEmpty()) {
                    Text(
                        stringResource(R.string.record_index_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column {
                        bands.forEachIndexed { position, band ->
                            if (position > 0) HorizontalDivider()
                            ListItem(
                                headlineContent = {
                                    Text(stringResource(R.string.record_index_band, band.youngestDays, band.oldestDays))
                                },
                                supportingContent = { Text(stringResource(R.string.record_count, band.count)) },
                                trailingContent = {
                                    Text(
                                        stringResource(R.string.record_index_contribution, band.scoreTenths / 10.0),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        item(key = "recent-summary", contentType = "summary") {
            Column {
                SectionHeading(stringResource(R.string.recent_summary), Modifier.padding(bottom = 8.dp))
                SummaryRow(stringResource(R.string.today), dates.count { it == today })
                HorizontalDivider()
                SummaryRow(stringResource(R.string.last_seven_days), weekCount)
            }
        }
        item(key = "totals", contentType = "summary") {
            Column {
                SectionHeading(stringResource(R.string.all_time), Modifier.padding(bottom = 8.dp))
                SummaryRow(stringResource(R.string.total_records), records.size)
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.total_experience)) },
                    trailingContent = { Text("0", style = MaterialTheme.typography.titleMedium) }
                )
            }
        }
        item(key = "trend", contentType = "breakdown") {
            StatisticsSection(
                title = stringResource(R.string.record_trend),
                options = TrendRanges,
                selected = selectedRange,
                onSelect = { selectedRange = it },
                message = if (trendCount == 0) {
                    stringResource(R.string.trend_empty, stringResource(TrendRanges[selectedRange]))
                } else {
                    stringResource(R.string.record_count, trendCount)
                }
            )
        }
        item(key = "distribution", contentType = "breakdown") {
            StatisticsSection(
                title = stringResource(R.string.record_distribution),
                options = DistributionOptions,
                selected = selectedDistribution,
                onSelect = { selectedDistribution = it },
                message = if (times.isEmpty()) {
                    stringResource(if (selectedDistribution == 0) R.string.weekday_empty else R.string.hour_empty)
                } else {
                    val weekdays = stringArrayResource(R.array.calendar_weekdays)
                    val counts = if (selectedDistribution == 0) {
                        times.groupingBy { it.dayOfWeek.value - 1 }.eachCount()
                    } else {
                        times.groupingBy { it.hour }.eachCount()
                    }
                    counts.toSortedMap().map { (key, count) ->
                        stringResource(
                            if (selectedDistribution == 0) R.string.weekday_count else R.string.hour_count,
                            if (selectedDistribution == 0) weekdays[key] else key,
                            count
                        )
                    }.joinToString("\n")
                }
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, count: Int) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = {
            Text(stringResource(R.string.record_count, count), style = MaterialTheme.typography.titleMedium)
        }
    )
}

// FlowRow lets filters wrap at large font scales on the project's Compose BOM.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatisticsSection(
    title: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    message: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading(title)
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(index) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(stringResource(label)) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else {
                        null
                    }
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Preview(name = "统计", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "统计 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun StatisticsPreview() {
    DaymarkTheme(dynamicColor = false) { StatisticsScreen() }
}
