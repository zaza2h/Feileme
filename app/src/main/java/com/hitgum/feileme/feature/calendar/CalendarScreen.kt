package com.hitgum.feileme.feature.calendar

import android.content.res.Configuration
import androidx.compose.animation.ExperimentalAnimationApi
import com.hitgum.feileme.navigation.rememberBackTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import com.hitgum.feileme.ui.components.pageValue
import java.util.EnumMap
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import com.hitgum.feileme.data.RecordType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.components.SectionHeading
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.data.RecordEdit
import com.hitgum.feileme.data.RecordChange
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

private enum class CalendarLevel { Days, Months, Years }

internal fun YearMonth.page() = (year - 1) * 12 + monthValue - 1

internal typealias DailyCounts = Map<LocalDate, Map<RecordType, Int>>

internal fun dailyCounts(records: List<FeilemeRecord>, zone: ZoneId): DailyCounts {
    val counts = HashMap<LocalDate, EnumMap<RecordType, Int>>()
    for (record in records) {
        val date = record.local(zone).toLocalDate()
        val day = counts.getOrPut(date) { EnumMap(RecordType::class.java) }
        day[record.type] = (day[record.type] ?: 0) + 1
    }
    return counts
}

@Composable
internal fun CalendarScreen(
    modifier: Modifier = Modifier,
    records: List<FeilemeRecord> = emptyList(),
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    recordEnabled: Boolean = true,
    clock: Clock = Clock.system(zone),
    predictiveBack: Boolean = true,
    cachedDays: Lazy<DailyCounts>? = null,
    onRecord: (RecordEdit) -> Unit = {}
) {
    var view by rememberSaveable { mutableStateOf(CalendarView.Month) }
    var anchor by rememberSaveable { mutableStateOf(today) }
    val pager = key(view) {
        rememberPagerState(initialPage = view.pageOf(anchor)) { view.pageCount }
    }
    var picked by rememberSaveable(view, pager.currentPage, today) { mutableStateOf<LocalDate?>(null) }
    val selectedDate = picked ?: today
    val daily = (cachedDays ?: remember(records, zone) { lazy { dailyCounts(records, zone) } })
        .pageValue(records.size)
    var editing by rememberSaveable(selectedDate, zone) { mutableStateOf<RecordType?>(null) }
    editing?.let { type ->
        val original = remember(records, type, selectedDate, zone) {
            records.filter { it.type == type && it.local(zone).toLocalDate() == selectedDate }
        }
        EditCountDialog(type, selectedDate, today, original,
            enabled = recordEnabled, onDismiss = { editing = null }, zone = zone, clock = clock) { entries ->
            val changes = RecordChange(entries - original.toSet(), original - entries.toSet())
            editing = null
            onRecord(RecordEdit(type, selectedDate.atStartOfDay(zone).toInstant(), zone,
                entries.size - original.size, changes))
        }
    }
    var trendFilter by rememberSaveable { mutableStateOf<RecordType?>(null) }
    FeilemeScreen(stringResource(R.string.nav_calendar), modifier, itemSpacing = 16.dp) {
        if (daily == null) {
            item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@FeilemeScreen
        }
        item(key = "views") {
            CalendarViewButtons(view) { option ->
                if (option != view) {
                    anchor = view.focusDate(pager.currentPage, anchor, today)
                    view = option
                }
            }
        }
        if (view != CalendarView.Month) {
            item(key = view.name) {
                CalendarTrend(view, pager, today, daily, trendFilter) { trendFilter = it }
            }
            return@FeilemeScreen
        }
        item(key = "month", contentType = "calendar") {
            MonthCalendar(pager, YearMonth.from(today).page(), today, daily, selectedDate, predictiveBack) {
                picked = it
            }
        }
        item(key = "dayRecords") {
            val totals = daily[selectedDate].orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeading(
                    if (selectedDate == today) stringResource(R.string.today_records)
                    else stringResource(R.string.selected_records, selectedDate.year,
                        selectedDate.monthValue, selectedDate.dayOfMonth)
                )
                RecordType.entries.forEach { type ->
                    DayRecordRow(type, totals[type] ?: 0, recordEnabled) { editing = type }
                }
            }
        }
    }
}

@Composable
internal fun RecordIcon(type: RecordType) {
    val night = type == RecordType.NOCTURNAL_EMISSION
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).background(
            if (night) colors.tertiaryContainer else colors.primaryContainer, CircleShape
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(if (night) R.drawable.ic_moon else R.drawable.ic_drop),
            contentDescription = null,
            tint = if (night) colors.onTertiaryContainer else colors.onPrimaryContainer
        )
    }
}

@Composable
internal fun recordLabel(type: RecordType) = stringResource(
    if (type == RecordType.NOCTURNAL_EMISSION) R.string.nocturnal_emission else R.string.masturbation
)

@Composable
private fun DayRecordRow(type: RecordType, count: Int, enabled: Boolean, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = recordLabel(type)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow)
            .clickable(enabled = enabled, role = Role.Button,
                onClickLabel = stringResource(R.string.edit_record_count, label), onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RecordIcon(type)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.record_count, count),
            style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun CalendarViewButtons(view: CalendarView, onSelect: (CalendarView) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val sources = remember { CalendarView.entries.map { MutableInteractionSource() } }
    val expansion = remember { sources.map { Animatable(0f, visibilityThreshold = 0.0005f) } }
    sources.forEachIndexed { index, source ->
        LaunchedEffect(source) {
            val amount = expansion[index]
            source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
                when (event) {
                    is PressInteraction.Press -> amount.animateTo(0.12f, tween(110))
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        // A scrolling parent can emit press and release in the same frame.
                        if (event is PressInteraction.Release && amount.value < 0.06f) {
                            amount.animateTo(0.06f, tween(55))
                        }
                        amount.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 480f))
                    }
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CalendarView.entries.forEachIndexed { index, option ->
            // Only immediate neighbours give up space. The middle borrows equally from both.
            val weight = when (option) {
                CalendarView.Week -> 1f + expansion[0].value - expansion[1].value / 2
                CalendarView.Month -> 1f + expansion[1].value - expansion[0].value - expansion[2].value
                CalendarView.Year -> 1f + expansion[2].value - expansion[1].value / 2
            }
            val active = view == option
            val background by animateColorAsState(
                if (active) colors.primary else colors.surfaceContainerHigh, label = "View background"
            )
            val foreground by animateColorAsState(
                if (active) colors.onPrimary else colors.onSurface, label = "View label"
            )
            Box(
                Modifier.weight(weight).heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(background)
                    .selectable(
                        selected = active, role = Role.RadioButton,
                        interactionSource = sources[index], indication = ripple()
                    ) { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(option.label), style = MaterialTheme.typography.labelLarge, color = foreground)
            }
        }
    }
}

internal fun monthAt(page: Int) = YearMonth.of(page / 12 + 1, page % 12 + 1)

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun MonthCalendar(
    pager: PagerState,
    currentPage: Int,
    today: LocalDate,
    daily: Map<LocalDate, Map<RecordType, Int>>,
    selectedDate: LocalDate,
    predictiveBack: Boolean,
    onSelectDate: (LocalDate) -> Unit
) {
    val weekdays = stringArrayResource(R.array.calendar_weekdays)
    val scope = rememberCoroutineScope()
    val month = monthAt(pager.currentPage)
    var level by rememberSaveable { mutableStateOf(CalendarLevel.Days) }
    var year by rememberSaveable { mutableIntStateOf(month.year) }
    var decade by rememberSaveable { mutableIntStateOf(month.year / 10 * 10) }
    val parentLevel = if (level == CalendarLevel.Years) CalendarLevel.Months else CalendarLevel.Days
    val levels = rememberBackTransition(level, parentLevel, predictiveBack) { level = parentLevel }
    fun showMonth(page: Int) {
        if (level == CalendarLevel.Days) scope.launch { pager.animateScrollToPage(page) }
        else pager.requestScrollToPage(page)
        level = CalendarLevel.Days
    }
    fun step(direction: Int) {
        when (level) {
            CalendarLevel.Days -> showMonth(pager.currentPage + direction)
            CalendarLevel.Months -> year += direction
            CalendarLevel.Years -> decade += direction * 10
        }
    }
    val title = when (level) {
        CalendarLevel.Days -> stringResource(R.string.calendar_year_month, month.year, month.monthValue)
        CalendarLevel.Months -> stringResource(R.string.calendar_year, year)
        CalendarLevel.Years -> stringResource(R.string.calendar_decade, maxOf(1, decade), decade + 9)
    }
    val position = when (level) {
        CalendarLevel.Days -> pager.currentPage
        CalendarLevel.Months -> year - 1
        CalendarLevel.Years -> decade / 10
    }
    val last = when (level) {
        CalendarLevel.Days -> pager.pageCount - 1
        CalendarLevel.Months -> 9998
        CalendarLevel.Years -> 999
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraLarge)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stack = maxWidth < 196.dp + 128.dp * LocalDensity.current.fontScale
            val heading: @Composable () -> Unit = {
                val titleModifier = if (level == CalendarLevel.Years) {
                    Modifier
                } else {
                    val action = stringResource(if (level == CalendarLevel.Days) R.string.choose_month else R.string.choose_year)
                    Modifier.clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = action) {
                            if (level == CalendarLevel.Days) {
                                year = month.year
                                level = CalendarLevel.Months
                            } else {
                                decade = year / 10 * 10
                                level = CalendarLevel.Years
                            }
                        }
                }
                Row(
                    titleModifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp))
                    if (level != CalendarLevel.Years) {
                        val angle by animateFloatAsState(
                            if (level == CalendarLevel.Months) 180f else 0f,
                            label = "Calendar title arrow"
                        )
                        Spacer(Modifier.size(4.dp))
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null,
                            modifier = Modifier.size(20.dp).rotate(angle))
                    }
                }
            }
            Column(Modifier.heightIn(min = 96.dp), verticalArrangement = Arrangement.Center) {
                if (stack) heading()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (!stack) heading()
                    Spacer(Modifier.weight(1f))
                    if (level != CalendarLevel.Days || pager.currentPage != currentPage || selectedDate != today) {
                        TextButton(onClick = { onSelectDate(today); showMonth(currentPage) }) { Text(stringResource(R.string.today)) }
                    }
                    val previous = when (level) {
                        CalendarLevel.Days -> R.string.previous_month
                        CalendarLevel.Months -> R.string.previous_year
                        CalendarLevel.Years -> R.string.previous_decade
                    }
                    val next = when (level) {
                        CalendarLevel.Days -> R.string.next_month
                        CalendarLevel.Months -> R.string.next_year
                        CalendarLevel.Years -> R.string.next_decade
                    }
                    IconButton(onClick = { step(-1) }, enabled = position > 0) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(previous))
                    }
                    IconButton(onClick = { step(1) }, enabled = position < last) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(next))
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val columns = if (maxWidth < 224.dp * density.fontScale) 2 else 4
            // Reserve the same space for all three levels, including two-column pickers.
            val gridHeight = with(density) {
                val line = MaterialTheme.typography.bodyLarge.lineHeight.toDp()
                val weekday = maxOf(32.dp, MaterialTheme.typography.labelLarge.lineHeight.toDp())
                val days = weekday + 8.dp + (maxOf(40.dp, line) + 8.dp) * 6
                val periods = maxOf(56.dp, line + 8.dp) * (16 / columns)
                maxOf(days, periods)
            }
            levels.Crossfade(modifier = Modifier.height(gridHeight)) { view ->
                if (view == CalendarLevel.Days) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                            weekdays.forEach { day ->
                                Box(Modifier.weight(1f).heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
                                    Text(day, style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.Top
                        ) { page ->
                            MonthGrid(monthAt(page), today, daily, weekdays, selectedDate, onSelectDate)
                        }
                    }
                } else {
                    PeriodGrid(view, year, decade, month, columns) { target ->
                        if (view == CalendarLevel.Years) {
                            year = target.year
                            level = CalendarLevel.Months
                        } else showMonth(target.page())
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodGrid(
    level: CalendarLevel,
    year: Int,
    decade: Int,
    month: YearMonth,
    columns: Int,
    onSelect: (YearMonth) -> Unit
) {
    val years = level == CalendarLevel.Years
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        repeat(16 / columns) { row ->
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                repeat(columns) { column ->
                    val index = row * columns + column
                    // Show adjacent periods in muted text, as in the Windows calendar.
                    val target = if (years) month.withYear(decade - 2 + index)
                        else YearMonth.of(year, 1).plusMonths(index.toLong())
                    val adjacent = if (years) target.year !in decade..decade + 9 else target.year != year
                    val picked = if (years) target.year == year else target == month
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (target.year in 1..9999) {
                            val label = if (years) target.year.toString()
                                else stringResource(R.string.calendar_month, target.monthValue)
                            val spoken = if (years) stringResource(R.string.calendar_year, target.year)
                                else stringResource(R.string.calendar_year_month, target.year, target.monthValue)
                            val background = if (picked) colors.primary else Color.Transparent
                            Box(
                                Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp)
                                    .clip(CircleShape).background(background)
                                    .clickable(role = Role.Button) { onSelect(target) }
                                    .semantics { selected = picked; contentDescription = spoken }
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyLarge,
                                    color = when {
                                        picked -> colors.onPrimary
                                        adjacent -> colors.outline
                                        else -> colors.onSurface
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    daily: Map<LocalDate, Map<RecordType, Int>>,
    weekdays: Array<String>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit
) {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val gridStart = month.atDay(1).minusDays(offset.toLong())
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                repeat(7) { weekday ->
                    val date = gridStart.plusDays((week * 7 + weekday).toLong())
                    val inMonth = date.month == month.month
                    val isToday = inMonth && date == today
                    val chosen = inMonth && date == selectedDate
                    val events = if (inMonth) daily[date].orEmpty() else emptyMap()
                    val enabled = inMonth && date <= today
                    val interactions = if (enabled) remember { MutableInteractionSource() } else null
                    Column(
                        Modifier.weight(1f).fillMaxHeight().then(
                            if (!inMonth) Modifier else Modifier.selectable(
                                selected = chosen, enabled = date <= today, role = Role.Button,
                                interactionSource = interactions, indication = null,
                                onClick = { onSelectDate(date) }
                            )
                        ).clearAndSetSemantics {
                            // Defer localized date and event formatting until semantics are queried.
                            if (inMonth) {
                                var label = resources.getString(
                                    R.string.calendar_date, date.year, date.monthValue, date.dayOfMonth, weekdays[weekday]
                                )
                                if (isToday) label = resources.getString(R.string.calendar_today, label)
                                for (type in RecordType.entries) {
                                    val count = events[type] ?: continue
                                    val name = resources.getString(if (type == RecordType.MASTURBATION)
                                        R.string.masturbation else R.string.nocturnal_emission)
                                    label = resources.getString(R.string.calendar_record_count, label, name, count)
                                }
                                contentDescription = label
                            }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.fillMaxWidth().weight(1f).drawBehind {
                                val radius = minOf(size.minDimension, 40.dp.toPx()) / 2
                                if (isToday) {
                                    val inset = if (chosen) 4.dp.toPx() else 0f
                                    drawCircle(colors.primary, (radius - inset).coerceAtLeast(0f))
                                }
                                if (chosen) {
                                    val stroke = 2.dp.toPx()
                                    drawCircle(colors.primary, radius - stroke / 2, style = Stroke(stroke))
                                }
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            // Keep the full cell tappable, but center feedback on the date only.
                            if (interactions != null) Spacer(
                                Modifier.size(40.dp).clip(CircleShape)
                                    .indication(interactions, ripple(bounded = false, radius = 20.dp))
                            )
                            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyLarge,
                                color = when {
                                    isToday -> colors.onPrimary
                                    chosen -> colors.primary
                                    date > today -> colors.outline
                                    inMonth -> colors.onSurface
                                    else -> colors.outline
                                })
                        }
                        if (events.isEmpty()) Spacer(Modifier.height(14.dp))
                        else Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
                            RecordMarkers(events)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordMarkers(events: Map<RecordType, Int>) {
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val digits = events.values.sumOf { if (it > 1) it.toString().length else 0 }
        val iconSize = minOf(14.dp, maxWidth / events.size)
        val showCounts = with(LocalDensity.current) {
            12.sp.toDp() <= maxHeight && iconSize * events.size + 7.sp.toDp() * digits <= maxWidth
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (type in RecordType.entries) {
                val count = events[type] ?: continue
                val night = type == RecordType.NOCTURNAL_EMISSION
                val tint = if (night) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                Icon(
                    painterResource(if (night) R.drawable.ic_moon else R.drawable.ic_drop),
                    contentDescription = null, modifier = Modifier.size(iconSize), tint = tint
                )
                if (count > 1 && showCounts) {
                    Text(count.toString(), color = tint, style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Preview(name = "日历", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "日历 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun CalendarPreview() {
    val today = LocalDate.of(2026, 12, 15)
    val zone = ZoneId.systemDefault()
    FeilemeTheme(dynamicColor = false) {
        CalendarScreen(today = today, zone = zone, records = listOf(0L, 4L, 9L).map {
            FeilemeRecord(it, today.minusDays(it).atStartOfDay(zone).toInstant())
        })
    }
}
