package com.hitgum.feileme.feature.statistics

import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.TimePrecision
import com.hitgum.feileme.data.completedGaps
import com.hitgum.feileme.data.recordIndexBands
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class Trend(val start: LocalDate, val counts: List<Int>, val previous: Int) {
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
    private val indexDates: List<LocalDate>
    val latest: Duration?
    val shortest: Duration?
    val longest: Duration?
    val mean: Duration?
    val median: Duration?

    init {
        // Convert each timestamp once. Only the aggregates and index dates survive construction.
        val history = ArrayList<FeilemeRecord>(records.size)
        val dates = ArrayList<LocalDate>()
        val counts = linkedMapOf<LocalDate, Int>()
        val byWeekday = IntArray(7)
        val byHour = IntArray(24)
        val periods = IntArray(4)
        val start = today.minusDays(29)
        for (record in records) {
            val local = record.local(zone)
            val date = local.toLocalDate()
            if (date > today) continue
            history.add(record)
            counts[date] = (counts[date] ?: 0) + 1
            if (record.type == RecordType.MASTURBATION) dates.add(date)
            byWeekday[date.dayOfWeek.value - 1]++
            if (record.exact || record.precision == TimePrecision.HOUR) byHour[local.hour]++
            if (date >= start && record.precision != TimePrecision.UNKNOWN) periods[local.hour / 6]++
        }
        days = counts
        total = history.size
        weekdays = byWeekday.toList()
        hours = byHour.toList()
        recent = RecentActivity(days.filterKeys { it >= start }.values.toList(), periods.toList())
        dates.sort()
        indexDates = dates

        val gaps = completedGaps(history)
        val ordered = gaps.sorted()
        latest = gaps.lastOrNull()
        shortest = ordered.firstOrNull()
        longest = ordered.lastOrNull()
        mean = if (gaps.isEmpty()) null else gaps.reduce(Duration::plus).dividedBy(gaps.size.toLong())
        median = if (gaps.isEmpty()) null else
            ordered[(ordered.size - 1) / 2].plus(ordered[ordered.size / 2]).dividedBy(2)
    }

    val first = days.keys.minOrNull()
    val excluded = total - hours.sum()
    val week = countSince(today.minusDays(today.dayOfWeek.value - 1L))
    val month = countSince(today.withDayOfMonth(1))
    private fun countSince(start: LocalDate) = days.entries.sumOf { if (it.key >= start) it.value else 0 }

    val historyDays = indexDates.firstOrNull()?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 } ?: 0
    val progression = RealmProgression(indexDates.toSet().size, (historyDays - 1L).coerceAtLeast(0))
    fun indexAt(offset: Int): Int {
        val day = today.minusDays(offset.toLong())
        val from = indexDates.binarySearch(day.minusDays(100)).let { if (it < 0) -it - 1 else it }
        val end = indexDates.binarySearch(day.plusDays(1)).let { if (it < 0) -it - 1 else it }
        return recordIndexBands(indexDates.subList(from, end), day).sumOf { it.scoreTenths }
    }
    val scores = (29 downTo 0).map(::indexAt)

    private val trends = List(3) { calculateTrend(it) }
    fun trend(range: Int): Trend = trends[range]

    private fun calculateTrend(range: Int): Trend {
        if (range == 2) {
            val previousEnd = today.minusYears(1)
            val start = today.withDayOfMonth(1).minusMonths(11)
            val previousStart = start.minusYears(1)
            val months = IntArray(12)
            for ((day, count) in days) {
                if (day >= start) months[ChronoUnit.MONTHS.between(start, day).toInt()] += count
            }
            return Trend(start, months.toList(),
                days.entries.sumOf { if (it.key >= previousStart && it.key <= previousEnd) it.value else 0 })
        }
        val size = if (range == 0) 7 else 30
        val start = today.minusDays(size - 1L)
        val previousStart = start.minusDays(size.toLong())
        return Trend(start, List(size) { days[start.plusDays(it.toLong())] ?: 0 },
            days.entries.sumOf { if (it.key >= previousStart && it.key < start) it.value else 0 })
    }
}
