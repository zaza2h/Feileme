package com.hitgum.feileme.feature.statistics

import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.TimePrecision
import com.hitgum.feileme.data.completedGaps
import com.hitgum.feileme.data.indexScoreTenths
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class Trend(
    val start: LocalDate,
    val counts: List<Int>,
    val comparison: ClosedRange<LocalDate>,
    val previous: Int
) {
    val total = counts.sum()
}

internal data class RecentActivity(val daily: List<Int>, val periods: List<Int>) {
    val activeDays = daily.size
    val repeatDays = daily.count { it > 1 }
    val timed = periods.sum()
    val majority = periods.indices.firstOrNull { timed >= 3 && periods[it] * 2 > timed }
}

internal class Statistics(records: List<FeilemeRecord>, val today: LocalDate, zone: ZoneId) {
    val days: Map<LocalDate, Int>
    val total: Int
    val weekdays: List<Int>
    val hours: List<Int>
    val recent: RecentActivity
    private val indexDates: LongArray
    private val activeDates: Int
    val latest: Duration?
    val shortest: Duration?
    val longest: Duration?
    val mean: Duration?
    val median: Duration?

    init {
        // Convert each timestamp once. Only the aggregates and index dates survive construction.
        val history = ArrayList<FeilemeRecord>(records.size)
        val dates = LongArray(records.size)
        var dateCount = 0
        var cachedDay = Long.MIN_VALUE
        var cachedDate = today
        val rules = zone.rules
        val counts = linkedMapOf<LocalDate, Int>()
        val byWeekday = IntArray(7)
        val byHour = IntArray(24)
        val periods = IntArray(4)
        val start = today.minusDays(29)
        for (record in records) {
            // Resolve the offset per instant, including both sides of DST transitions.
            val offset = record.recordedZone?.let { ZoneId.of(it).rules } ?: rules
            val seconds = record.time.epochSecond + offset.getOffset(record.time).totalSeconds
            val day = Math.floorDiv(seconds, 86400L)
            if (day != cachedDay) {
                cachedDate = LocalDate.ofEpochDay(day)
                cachedDay = day
            }
            val date = cachedDate
            val hour = (Math.floorMod(seconds, 86400L) / 3600).toInt()
            if (date > today) continue
            history.add(record)
            counts[date] = (counts[date] ?: 0) + 1
            if (record.type == RecordType.MASTURBATION) dates[dateCount++] = day
            byWeekday[date.dayOfWeek.value - 1]++
            if (record.exact || record.precision == TimePrecision.HOUR) byHour[hour]++
            if (date >= start && record.precision != TimePrecision.UNKNOWN) periods[hour / 6]++
        }
        days = counts
        total = history.size
        weekdays = byWeekday.toList()
        hours = byHour.toList()
        recent = RecentActivity(days.filterKeys { it >= start }.values.toList(), periods.toList())
        indexDates = if (dateCount == dates.size) dates else dates.copyOf(dateCount)
        indexDates.sort()
        activeDates = indexDates.indices.count { it == 0 || indexDates[it] != indexDates[it - 1] }

        val gaps = completedGaps(history)
        latest = gaps.lastOrNull()
        gaps.sort()
        shortest = gaps.firstOrNull()
        longest = gaps.lastOrNull()
        mean = if (gaps.isEmpty()) null else gaps.reduce(Duration::plus).dividedBy(gaps.size.toLong())
        median = if (gaps.isEmpty()) null else
            gaps[(gaps.size - 1) / 2].plus(gaps[gaps.size / 2]).dividedBy(2)
    }

    val first = days.keys.minOrNull()
    val excluded = total - hours.sum()
    val week = countSince(today.minusDays(today.dayOfWeek.value - 1L))
    val month = countSince(today.withDayOfMonth(1))
    private fun countSince(start: LocalDate) = days.entries.sumOf { if (it.key >= start) it.value else 0 }

    val historyDays = indexDates.firstOrNull()?.let { (today.toEpochDay() - it).toInt() + 1 } ?: 0
    val progression = RealmProgression(activeDates, (historyDays - 1L).coerceAtLeast(0))
    fun indexAt(offset: Int): Int = indexScoreTenths(indexDates, today.toEpochDay() - offset)
    val scores = (29 downTo 0).map(::indexAt)

    private val trends = List(3) { calculateTrend(it) }
    fun trend(range: Int): Trend = trends[range]

    private fun calculateTrend(range: Int): Trend {
        if (range == 2) {
            val start = today.withDayOfMonth(1).minusMonths(11)
            val comparison = start.minusYears(1)..today.minusYears(1)
            val months = IntArray(12)
            for ((day, count) in days) {
                if (day >= start) months[ChronoUnit.MONTHS.between(start, day).toInt()] += count
            }
            return Trend(start, months.toList(), comparison,
                days.entries.sumOf { if (it.key in comparison) it.value else 0 })
        }
        val size = if (range == 0) 7 else 30
        val start = today.minusDays(size - 1L)
        val comparison = start.minusDays(size.toLong())..start.minusDays(1)
        return Trend(start, List(size) { days[start.plusDays(it.toLong())] ?: 0 }, comparison,
            days.entries.sumOf { if (it.key in comparison) it.value else 0 })
    }
}
