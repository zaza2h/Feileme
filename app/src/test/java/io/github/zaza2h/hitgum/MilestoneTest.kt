package io.github.zaza2h.hitgum.feature.home

import io.github.zaza2h.hitgum.data.DaymarkRecord
import java.time.Duration
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class MilestoneTest {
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
        assertNull(longestCompletedGap(emptyList()))
        assertNull(longestCompletedGap(records.take(1)))
        assertEquals(Duration.ofDays(9), longestCompletedGap(records))
    }
}
