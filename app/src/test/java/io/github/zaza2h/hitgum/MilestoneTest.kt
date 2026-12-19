package io.github.zaza2h.hitgum.feature.home

import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.TimePrecision
import java.time.ZoneId
import java.time.LocalDate
import java.time.Duration
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class MilestoneTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val start = LocalDate.of(2026, 1, 1).atStartOfDay(zone)

    private fun unknown(day: Long) = DaymarkRecord(
        day, start.plusDays(day).toInstant(), precision = TimePrecision.UNKNOWN,
        latestPossible = start.plusDays(day + 1).toInstant().minusMillis(1), recordedZone = zone.id
    )

    @Test fun weekRequiresSevenFullDays() {
        val week = Duration.ofDays(7)
        assertFalse(reachedWeek(week.minusMillis(1)))
        assertTrue(reachedWeek(week))
        assertTrue(reachedWeek(week.plusDays(1)))
    }

    @Test fun longestUsesConsecutiveRecords() {
        val records = listOf(0L, 2L, 11L, 14L).map {
            DaymarkRecord(it, Instant.EPOCH.plus(Duration.ofDays(it)))
        }
        assertNull(gapHistory(emptyList(), zone).longestAt(start))
        assertNull(gapHistory(records.take(1), zone).completed)
        assertEquals(HomeGap(Duration.ofDays(9), false), gapHistory(records, zone).completed)
    }

    @Test fun importedDaysIncludeDuplicatesAndOngoingGap() {
        val history = gapHistory(listOf(unknown(23), unknown(0), unknown(0)), zone)
        assertEquals(HomeGap(Duration.ofDays(23), true), history.longestAt(start.plusDays(24)))
        assertEquals(HomeGap(Duration.ofDays(24), true), history.longestAt(start.plusDays(47)))
        assertEquals(HomeGap(Duration.ZERO, true), gapHistory(listOf(unknown(0)), zone).longestAt(start.plusHours(5)))
    }

    @Test fun unknownDaySplitsExactGapAndExactWinsTie() {
        val rows = listOf(DaymarkRecord(1, start.toInstant()), unknown(5),
            DaymarkRecord(2, start.plusDays(8).plusHours(18).toInstant()))
        val history = gapHistory(rows, zone)
        assertEquals(HomeGap(Duration.ofDays(5), true), history.completed)
        assertEquals(HomeGap(Duration.ofDays(5), false), history.longestAt(start.plusDays(13).plusHours(18)))
        val extended = rows + DaymarkRecord(3, start.plusDays(14).toInstant())
        assertEquals(HomeGap(Duration.ofHours(126), false), gapHistory(extended, zone).completed)
    }
}
