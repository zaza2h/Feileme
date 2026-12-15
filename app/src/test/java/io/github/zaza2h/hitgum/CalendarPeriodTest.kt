package io.github.zaza2h.hitgum

import io.github.zaza2h.hitgum.feature.calendar.CalendarView
import io.github.zaza2h.hitgum.feature.calendar.trendValues
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarPeriodTest {
    @Test fun weekCrossesYearAndStopsAtToday() {
        val today = LocalDate.of(2026, 1, 1)
        val view = CalendarView.Week
        val start = view.start(view.pageOf(today))
        assertEquals(LocalDate.of(2025, 12, 29), start)
        val counts = mapOf(start to 2, today to 3, today.plusDays(1) to 5)
        assertEquals(listOf(2, 0, 0, 3, null, null, null), trendValues(view, start, today, counts))
    }

    @Test fun leapYearIncludesFebruary29AndSkipsLaterDates() {
        val start = LocalDate.of(2024, 1, 1)
        val today = LocalDate.of(2024, 3, 5)
        val counts = mapOf(start.minusDays(1) to 7, start.plusMonths(1) to 1,
            LocalDate.of(2024, 2, 29) to 4, today.plusDays(1) to 2)
        val result = trendValues(CalendarView.Year, start, today, counts)
        assertEquals(listOf(0, 5, 0) + List<Int?>(9) { null }, result)
        assertEquals(List<Int?>(12) { null }, trendValues(CalendarView.Year, start.plusYears(1), today, counts))
    }

    @Test fun viewSwitchPreservesDateAndRespectsPageBoundaries() {
        val today = LocalDate.of(2026, 12, 15)
        for (view in CalendarView.entries) {
            assertEquals(today, view.focusDate(view.pageOf(today), today, today))
            assertEquals(0, view.pageOf(LocalDate.of(1, 1, 1)))
            assertEquals(view.pageCount - 1, view.pageOf(LocalDate.of(9999, 12, 31)))
        }
    }
}
