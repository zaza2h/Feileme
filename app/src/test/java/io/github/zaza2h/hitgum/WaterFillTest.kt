package io.github.zaza2h.hitgum.feature.home

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterFillTest {
    @Test fun customCycleRecalculatesFromSameRecord() {
        val elapsed = Duration.ofHours(12)
        assertEquals(.5f, waterFill(elapsed, 24), 0f)
        assertEquals(.25f, waterFill(elapsed, 48), 0f)
        assertEquals(1f, waterFill(elapsed, 6), 0f)
    }

    @Test fun startsFullAndResetsOnRecord() {
        assertEquals(1f, waterFill(null), 0f)
        assertEquals(0f, waterFill(Duration.ZERO), 0f)
    }

    @Test fun refillsLinearlyAndClampsAtBothEnds() {
        assertEquals(0f, waterFill(Duration.ofSeconds(-1)), 0f)
        assertEquals(.5f, waterFill(Duration.ofHours(36)), 0f)
        assertEquals(1f, waterFill(Duration.ofHours(72)), 0f)
        assertEquals(1f, waterFill(Duration.ofDays(365)), 0f)
    }
}
