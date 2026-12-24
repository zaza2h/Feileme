package com.hitgum.feileme

import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.TimePrecision
import com.hitgum.feileme.feature.statistics.Statistics
import com.hitgum.feileme.feature.statistics.comparisonLabel
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class StatisticsTest {
    @Test fun trendComparisonDatesFollowTheCountedPeriod() {
        fun label(day: String, range: Int): String {
            val today = LocalDate.parse(day)
            return Statistics(emptyList(), today, ZoneOffset.UTC).trend(range).comparisonLabel(today)
        }
        assertEquals("12月11日–12月17日", label("2026-12-24", 0))
        assertEquals("2025年12月28日–2026年1月3日", label("2026-01-10", 0))
        assertEquals("2025年12月3日–2026年1月1日", label("2026-01-31", 1))
        assertEquals("2022年3月1日–2023年2月28日", label("2024-02-29", 2))
        assertEquals("2025年1月1日–12月24日", label("2026-12-24", 2))
    }

    @Test fun largeHistoryAcrossLocalMidnight() {
        val midnight = LocalDate.of(2025, 1, 2)
        val east = ZoneOffset.ofHours(8)
        val start = midnight.atStartOfDay().toInstant(east).minusSeconds(25000)
        val rows = List(50000) { FeilemeRecord(it.toLong(), start.plusSeconds(it.toLong())) }
        val local = Statistics(rows, midnight, east)
        assertEquals(50000, local.total)
        assertEquals(25000, local.days[midnight])
        assertEquals(25000, local.days[midnight.minusDays(1)])
        assertEquals(50000, Statistics(rows, midnight, ZoneOffset.UTC).days[midnight.minusDays(1)])
    }

    @Test fun recentActivityUsesThirtyLocalDaysAndOnlyKnownPeriods() {
        val recent = Statistics(listOf(
            record(30, 2), record(-1, 3), record(29, 18), record(0, 23),
            record(1, 18).copy(precision = TimePrecision.PERIOD),
            record(0, 6).copy(precision = TimePrecision.HOUR),
            record(2).copy(precision = TimePrecision.UNKNOWN)
        ), today, zone).recent
        assertEquals(4, recent.activeDays)
        assertEquals(1, recent.repeatDays)
        assertEquals(listOf(0, 1, 0, 3), recent.periods)
        assertEquals(3, recent.majority)
    }

    @Test fun recentActivityAvoidsClaimsWithFewOrSplitObservations() {
        assertEquals(0, Statistics(listOf(record(30)), today, zone).recent.activeDays)
        val pair = listOf(record(1), record(2))
        assertNull(Statistics(pair, today, zone).recent.majority)
        assertNull(Statistics(pair + listOf(record(3, 12), record(4, 17)), today, zone).recent.majority)
    }

    @Test fun partialTimesNeverCreateArtificialGapsOrMidnightCounts() {
        val now = today.atTime(18, 30).toInstant(zone)
        fun partial(day: Long, precision: TimePrecision, hour: Int = 0) =
            FeilemeRecord.entry(123, RecordType.MASTURBATION, today.minusDays(day), zone, now, precision, hour)!!
        val unknown = partial(1, TimePrecision.UNKNOWN)
        val approximate = partial(0, TimePrecision.HOUR, 14)
        val period = partial(0, TimePrecision.PERIOD, 8)
        val stats = Statistics(listOf(record(2, 10), unknown, record(0, 7), period, approximate,
            record(0, 14), record(0, 15), record(0, 17)), today, zone)
        assertEquals(8, stats.total)
        assertEquals(2, stats.excluded)
        assertEquals(0, stats.hours[0])
        assertEquals(2, stats.hours[14])
        assertEquals(Duration.ofHours(2), stats.mean)
        assertEquals(stats.mean, stats.shortest)
        assertEquals(stats.mean, stats.longest)
        assertEquals(today.minusDays(1), unknown.local(ZoneOffset.ofHours(-7)).toLocalDate())
        assertNull(FeilemeRecord.entry(0, RecordType.MASTURBATION, today, zone, now, TimePrecision.EXACT, 18, 31))
        assertNull(FeilemeRecord.entry(0, RecordType.MASTURBATION, today, zone, now, TimePrecision.HOUR, 19))
    }

    private val today = LocalDate.of(2026, 1, 2)
    private val zone = ZoneOffset.ofHours(8)
    private fun record(days: Long, hour: Int = 0, type: RecordType = RecordType.MASTURBATION) =
        FeilemeRecord(days * 24 + hour, today.minusDays(days).atTime(hour, 0).toInstant(zone), type)

    @Test fun periodsAndDistributionsUseLocalDays() {
        val stats = Statistics(listOf(record(0), record(0, 7), record(4), record(5), record(7),
            record(30), record(365), record(-1)), today, zone)
        assertEquals(3, stats.week)
        assertEquals(2, stats.month)
        assertEquals(7, stats.total)
        assertEquals(6, stats.days.size)
        assertEquals(6, stats.hours[0])
        assertEquals(7, stats.weekdays.sum())
        assertEquals(listOf(0, 1, 1, 0, 0, 0, 2), stats.trend(0).counts)
        assertEquals(1, stats.trend(0).previous)
        assertEquals(5, stats.trend(1).total)
        assertEquals(1, stats.trend(1).previous)
        assertEquals(6, stats.trend(2).total)
        assertEquals(1, stats.trend(2).previous)
    }

    @Test fun gapsAreChronologicalAndIncludeSameDay() {
        val stats = Statistics(listOf(record(0, 2), record(0), record(0, 10)), today, zone)
        assertEquals(Duration.ofHours(2), stats.shortest)
        assertEquals(Duration.ofHours(8), stats.latest)
        assertEquals(Duration.ofHours(5), stats.median)
        assertEquals(stats.mean, stats.median)
        assertEquals(stats.longest, stats.latest)
    }

    @Test fun indexMatchesHomeAndExcludesLaterDates() {
        val stats = Statistics(listOf(record(100), record(10), record(0),
            record(0, 8, RecordType.NOCTURNAL_EMISSION)), today, zone)
        assertEquals(57, stats.scores.last())
        assertEquals(33, stats.indexAt(1))
        assertEquals(30, stats.indexAt(100))
        assertEquals(4, stats.total)
    }

    @Test fun missingHistoryHasNoGap() {
        val stats = Statistics(emptyList(), today, zone)
        assertNull(stats.median)
        assertNull(stats.mean)
        assertEquals(List(30) { 0 }, stats.scores)
        assertNull(Statistics(listOf(record(0)), today, zone).latest)
    }
}
