package com.hitgum.feileme.feature.calendar

import com.hitgum.feileme.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private val firstMonday = LocalDate.of(1, 1, 1)

internal enum class CalendarView(val label: Int, val pageCount: Int) {
    Week(R.string.view_week, (ChronoUnit.WEEKS.between(firstMonday, LocalDate.of(9999, 12, 31)) + 1).toInt()),
    Month(R.string.view_month, 9999 * 12),
    Year(R.string.view_year, 9999);

    fun pageOf(date: LocalDate): Int = when (this) {
        Week -> ChronoUnit.WEEKS.between(firstMonday, date).toInt()
        Month -> YearMonth.from(date).page()
        Year -> date.year - 1
    }

    fun start(page: Int): LocalDate = when (this) {
        Week -> firstMonday.plusWeeks(page.toLong())
        Month -> monthAt(page).atDay(1)
        Year -> LocalDate.of(page + 1, 1, 1)
    }

    fun focusDate(page: Int, anchor: LocalDate, today: LocalDate): LocalDate = when (page) {
        pageOf(anchor) -> anchor
        pageOf(today) -> today
        else -> start(page)
    }
}

// A missing point is in the future. A zero is an elapsed day or month with no records.
internal fun trendValues(
    view: CalendarView,
    start: LocalDate,
    today: LocalDate,
    counts: Map<LocalDate, Int>
): List<Int?> = trendValues(view, start, today) { counts[it] ?: 0 }

internal fun trendValues(
    view: CalendarView,
    start: LocalDate,
    today: LocalDate,
    count: (LocalDate) -> Int
): List<Int?> = when (view) {
    CalendarView.Week -> List(7) { i ->
        val day = start.plusDays(i.toLong())
        if (day > today) null else count(day)
    }
    CalendarView.Year -> {
        val totals = IntArray(12)
        var day = start
        while (day.year == start.year && day <= today) {
            totals[day.monthValue - 1] += count(day)
            day = day.plusDays(1)
        }
        List(12) { i -> if (start.plusMonths(i.toLong()) > today) null else totals[i] }
    }
    CalendarView.Month -> error("Month uses the calendar grid")
}
