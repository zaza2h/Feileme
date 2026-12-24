package com.hitgum.feileme

import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.updatedRecords
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.recordIndexBands
import com.hitgum.feileme.feature.calendar.dailyCounts
import com.hitgum.feileme.feature.home.timelineBands
import com.hitgum.feileme.navigation.nextRefreshMillis
import com.hitgum.feileme.feature.statistics.Statistics
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RuntimeOptimizationTest {
    @Test fun repeatedDatesAndDstMatchCalendarAndIndexForEveryOffset() {
        val zone = java.time.ZoneId.of("America/New_York")
        val today = java.time.LocalDate.of(2024, 11, 4)
        val overlap = Instant.parse("2024-11-03T05:30:00Z")
        val rows = List(3600) { i ->
            FeilemeRecord(i.toLong(), overlap.plusSeconds((1L - i) * 3600),
                recordedZone = if (i % 7 == 0) "Asia/Kathmandu" else null)
        } + FeilemeRecord(3600, Instant.ofEpochSecond(-1))
        val stats = Statistics(rows, today, zone)
        val local = rows.map { it.local(zone) }
        val dates = local.map { it.toLocalDate() }
        assertEquals(dates.groupingBy { it }.eachCount(), stats.days)
        assertEquals(List(24) { h -> local.count { it.hour == h } }, stats.hours)
        for (offset in 0..150) {
            val expected = recordIndexBands(dates, today.minusDays(offset.toLong())).sumOf { it.scoreTenths }
            assertEquals(expected, stats.indexAt(offset))
        }
    }

    @Test fun wakeAtElapsedMinuteOrMidnight() {
        val now = ZonedDateTime.parse("2026-12-19T18:00:40.500+08:00")
        assertEquals(19_500L, nextRefreshMillis(now, now.toInstant().minusMillis(100_500)))
        assertEquals(60_000L, nextRefreshMillis(now, now.toInstant()))
        val late = now.withHour(23).withMinute(59)
        assertEquals(19_500L, nextRefreshMillis(late, late.toInstant()))
        val spring = ZonedDateTime.parse("2026-03-08T00:00:00-05:00[America/New_York]")
        assertEquals(23 * 3600_000L, nextRefreshMillis(spring, null))
    }

    @Test fun cachedSummariesRespectRecordedZonesAndWindowEdges() {
        val today = java.time.LocalDate.of(2026, 12, 19)
        val rows = listOf(99L, 100L, 0L, -1L, 1L, 1L).mapIndexed { i, age ->
            val offset = if (i % 2 == 0) ZoneOffset.MAX else ZoneOffset.MIN
            FeilemeRecord(i.toLong(), today.minusDays(age).atStartOfDay().toInstant(offset),
                recordedZone = offset.id)
        }
        val zone = ZoneOffset.UTC
        val dates = rows.map { it.local(zone).toLocalDate() }
        assertEquals(recordIndexBands(dates, today), timelineBands(rows, today, zone))
        val mixed = rows + rows.last().copy(id = 7, type = RecordType.NOCTURNAL_EMISSION)
        val expected = mixed.groupBy { it.local(zone).toLocalDate() }
            .mapValues { (_, events) -> events.groupingBy { it.type }.eachCount() }
        assertEquals(expected, dailyCounts(mixed, zone))
        val stats = Statistics(mixed, today, zone)
        assertEquals(6, stats.total)
        assertEquals(3, stats.trend(0).counts[5])
        assertEquals(4, stats.trend(0).total)
    }

    @Test fun largeHistoryEditAndDeletionKeepTimeAndIdOrder() {
        val rows = List(50_000) { FeilemeRecord(it + 1L, Instant.ofEpochSecond(it / 2L * 3600)) }
        val removed = listOf(rows.first(), rows[1234], rows.last())
        val added = removed.reversed().map { it.copy(time = rows[301].time) }
        val result = updatedRecords(rows, added, removed)
        assertEquals(((rows - removed.toSet()) + added).sortedWith(compareBy({ it.time }, { it.id })), result)
        assertEquals(rows - removed.toSet(), updatedRecords(result, emptyList(), added))
        val today = rows.last().local(ZoneOffset.UTC).toLocalDate()
        val stats = Statistics(result, today, ZoneOffset.UTC)
        assertEquals(rows.size, stats.total)
        assertEquals(result.count { it.local(ZoneOffset.UTC).toLocalDate() >= today.minusDays(6) }, stats.trend(0).total)
    }
}
