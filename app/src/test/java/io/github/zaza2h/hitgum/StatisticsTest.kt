package io.github.zaza2h.hitgum

import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordType
import io.github.zaza2h.hitgum.data.TimePrecision
import io.github.zaza2h.hitgum.feature.statistics.Statistics
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class StatisticsTest {
    @Test fun partialTimesNeverCreateArtificialGapsOrMidnightCounts() {
        val now = today.atTime(18, 30).toInstant(zone)
        fun partial(day: Long, precision: TimePrecision, hour: Int = 0) =
            DaymarkRecord.entry(123, RecordType.MASTURBATION, today.minusDays(day), zone, now, precision, hour)!!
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
        assertNull(DaymarkRecord.entry(0, RecordType.MASTURBATION, today, zone, now, TimePrecision.EXACT, 18, 31))
        assertNull(DaymarkRecord.entry(0, RecordType.MASTURBATION, today, zone, now, TimePrecision.HOUR, 19))
    }

    private val today = LocalDate.of(2026, 1, 2)
    private val zone = ZoneOffset.ofHours(8)
    private fun record(days: Long, hour: Int = 0, type: RecordType = RecordType.MASTURBATION) =
        DaymarkRecord(days * 24 + hour, today.minusDays(days).atTime(hour, 0).toInstant(zone), type)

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
