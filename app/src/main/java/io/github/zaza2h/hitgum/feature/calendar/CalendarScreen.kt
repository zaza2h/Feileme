package io.github.zaza2h.hitgum.feature.calendar

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.components.SectionHeading
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
internal fun CalendarScreen(
    modifier: Modifier = Modifier,
    records: List<DaymarkRecord> = emptyList(),
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
) {
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).plusMonths(monthOffset.toLong())
    val counts = remember(records, zone) { records.groupingBy { it.time.atZone(zone).toLocalDate() }.eachCount() }
    val yearCount = counts.filterKeys { it.year == month.year }.values.sum()

    DaymarkScreen(stringResource(R.string.nav_calendar), modifier) {
        item(key = "month", contentType = "calendar") {
            MonthCalendar(
                month = month,
                today = today,
                counts = counts,
                onPrevious = { monthOffset-- },
                onNext = { monthOffset++ },
                onCurrentMonth = { monthOffset = 0 }
            )
        }
        item(key = "year", contentType = "empty") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeading(stringResource(R.string.yearly_records))
                Text(
                    if (yearCount == 0) stringResource(R.string.yearly_empty)
                    else stringResource(R.string.record_count, yearCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

// DatePicker selects a date. This grid is a read-only overview of the month.
@Composable
private fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    counts: Map<LocalDate, Int>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrentMonth: () -> Unit
) {
    val weekdays = stringArrayResource(R.array.calendar_weekdays)
    val weeks = remember(month) {
        val firstDayIndex = month.atDay(1).dayOfWeek.value - 1
        val weekCount = (firstDayIndex + month.lengthOfMonth() + 6) / 7
        List(weekCount * 7) { index ->
            (index - firstDayIndex + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
        }.chunked(7)
    }

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.previous_month))
                }
                SectionHeading(
                    stringResource(R.string.calendar_month, month.year, month.monthValue),
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                )
                IconButton(onClick = onNext) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.next_month))
                }
            }
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                weekdays.forEach { day ->
                    Box(Modifier.weight(1f).heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
                        Text(day, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(
                            Modifier.weight(1f).heightIn(min = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                val formatted = stringResource(
                                    R.string.calendar_date, date.year, date.monthValue,
                                    date.dayOfMonth, weekdays[date.dayOfWeek.value - 1]
                                )
                                val isToday = date == today
                                val description = if (isToday) {
                                    stringResource(R.string.calendar_today, formatted)
                                } else {
                                    formatted
                                }
                                val count = counts[date] ?: 0
                                val spokenDate = if (count > 0) {
                                    stringResource(R.string.calendar_record_count, description, count)
                                } else {
                                    description
                                }
                                Surface(
                                    modifier = Modifier.clearAndSetSemantics { contentDescription = spokenDate },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isToday) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = if (isToday) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                    border = if (isToday) BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                        else null
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium)
                                        if (count > 0) {
                                            Box(Modifier.size(4.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = onCurrentMonth,
                enabled = month != YearMonth.from(today),
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.return_to_current_month)) }
        }
    }
}

@Preview(name = "日历", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "日历 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun CalendarPreview() {
    DaymarkTheme(dynamicColor = false) { CalendarScreen() }
}
