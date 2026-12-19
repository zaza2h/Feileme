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
            listOf(IndexBand(0, 3, 90), IndexBand(10, 2, 54), IndexBand(20, 1, 24), IndexBand(90, 1, 3)),
            bands
        )
        assertEquals(171, bands.sumOf(IndexBand::scoreTenths))
    }

    @Test
    fun emptyHistoryHasNoContributions() {
        assertEquals(emptyList<IndexBand>(), recordIndexBands(emptyList(), today))
    }
}
