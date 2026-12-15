package io.github.zaza2h.hitgum

import io.github.zaza2h.hitgum.data.IndexBand
import io.github.zaza2h.hitgum.data.recordIndexBands
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordIndexTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun weightsStepDownAtTenDayBoundariesAndExpireAtOneHundredDays() {
        val ages = listOf(0L, 0L, 9L, 10L, 19L, 20L, 99L, 100L, -1L)
        val bands = recordIndexBands(ages.map(today::minusDays), today)
        assertEquals(
            listOf(IndexBand(0, 2, 60), IndexBand(7, 2, 57), IndexBand(14, 2, 51), IndexBand(98, 1, 3)),
            bands
        )
        assertEquals(171, bands.sumOf(IndexBand::scoreTenths))
    }

    @Test
    fun weeklyBandsIncludeTodayAndStopAtDay99() {
        val bands = recordIndexBands((0L..100L).map(today::minusDays), today)
        assertEquals(15, bands.size)
        assertEquals(List(14) { 7 } + 2, bands.map { it.count })
        assertEquals((0..99).toList(), bands.flatMap { it.youngestDays..it.oldestDays })
    }

    @Test
    fun emptyHistoryHasNoContributions() {
        assertEquals(emptyList<IndexBand>(), recordIndexBands(emptyList(), today))
    }
}
