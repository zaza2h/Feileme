package io.github.zaza2h.hitgum.feature.statistics

import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordType
import io.github.zaza2h.hitgum.data.TimePrecision
import io.github.zaza2h.hitgum.data.completedGaps
import io.github.zaza2h.hitgum.data.recordIndexBands
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class Trend(val start: LocalDate, val counts: List<Int>, val previous: Int) {
    val total = counts.sum()
}

internal class Statistics(records: List<DaymarkRecord>, val today: LocalDate, zone: ZoneId) {
    private val history = records.filter { it.local(zone).toLocalDate() <= today }
    private val dates = history.map { it.local(zone).toLocalDate() }
    val days = dates.groupingBy { it }.eachCount()
    val first = dates.minOrNull()
    val total = dates.size
    val week = dates.count { it >= today.minusDays(today.dayOfWeek.value - 1L) }
    val month = dates.count { it >= today.withDayOfMonth(1) }
    val weekdays = IntArray(7).apply { dates.forEach { this[it.dayOfWeek.value - 1]++ } }.toList()
    val hours = IntArray(24).apply {
        history.forEach { if (it.exact || it.precision == TimePrecision.HOUR) this[it.local(zone).hour]++ }
    }.toList()
    val excluded = total - hours.sum()

    private val indexDates = history.filter { it.type == RecordType.MASTURBATION }
        .map { it.local(zone).toLocalDate() }.sorted()
    val historyDays = indexDates.firstOrNull()?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 } ?: 0
    val progression = RealmProgression(indexDates.toSet().size, (historyDays - 1L).coerceAtLeast(0))
    fun indexAt(offset: Int): Int {
        val day = today.minusDays(offset.toLong())
        val from = indexDates.binarySearch(day.minusDays(100)).let { if (it < 0) -it - 1 else it }
        val end = indexDates.binarySearch(day.plusDays(1)).let { if (it < 0) -it - 1 else it }
        return recordIndexBands(indexDates.subList(from, end), day).sumOf { it.scoreTenths }
    }
    val scores = (29 downTo 0).map(::indexAt)

    private val gaps = completedGaps(history)
    private val ordered = gaps.sorted()
    val latest = gaps.lastOrNull()
    val shortest = ordered.firstOrNull()
    val longest = ordered.lastOrNull()
    val mean = if (gaps.isEmpty()) null else gaps.reduce(Duration::plus).dividedBy(gaps.size.toLong())
    val median = if (gaps.isEmpty()) null else
        ordered[(ordered.size - 1) / 2].plus(ordered[ordered.size / 2]).dividedBy(2)

    fun trend(range: Int): Trend {
        if (range == 2) {
            val start = today.withDayOfMonth(1).minusMonths(11)
            val months = dates.groupingBy { it.withDayOfMonth(1) }.eachCount()
            return Trend(start, List(12) { months[start.plusMonths(it.toLong())] ?: 0 },
                dates.count { it in start.minusYears(1)..today.minusYears(1) })
        }
        val size = if (range == 0) 7 else 30
        val start = today.minusDays(size - 1L)
        return Trend(start, List(size) { days[start.plusDays(it.toLong())] ?: 0 },
            dates.count { it >= start.minusDays(size.toLong()) && it < start })
    }
}
