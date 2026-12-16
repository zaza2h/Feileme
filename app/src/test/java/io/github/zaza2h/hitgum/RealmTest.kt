package io.github.zaza2h.hitgum

import io.github.zaza2h.hitgum.feature.statistics.realmGroups
import io.github.zaza2h.hitgum.feature.statistics.Statistics
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordType
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class RealmTest {
    @Test fun allRanksAreDistinctAndOrdered() {
        val ranks = realmGroups.flatMap { it.ranks }
        assertEquals((0..121).toList(), ranks.map { it.level })
        assertEquals(122, ranks.map { it.title }.distinct().size)
        assertEquals("三星撸王", ranks[48].title)
        assertEquals("九转撸尊", ranks[90].title)
        assertEquals("低级半圣", ranks[91].title)
        assertEquals("一星撸圣初期", ranks[94].title)
        assertEquals("九星撸圣后期", ranks[120].title)
        assertEquals("撸帝", ranks[121].title)
        assertEquals(11220, ranks.last().requiredXp)
    }

    private val today = LocalDate.of(2026, 12, 17)
    private fun record(age: Long) = DaymarkRecord(age, today.minusDays(age).atStartOfDay().toInstant(ZoneOffset.UTC))
    private fun xp(vararg records: DaymarkRecord) = Statistics(records.toList(), today, ZoneOffset.UTC).progression

    @Test fun editAndDeleteRecalculateBothSources() {
        val oldest = record(12)
        val first = record(0)
        val second = first.copy(id = 99)
        val night = record(50).copy(type = RecordType.NOCTURNAL_EMISSION)
        assertEquals(44L, xp(first, second, oldest, night, record(-1)).total)
        assertEquals(44L, xp(first, oldest).total)
        assertEquals(34L, xp(oldest).total)
        assertEquals(10L, xp(first, second).total)
        assertEquals(0L, xp(night).total)
        assertEquals(0, xp().rank.level)
        assertEquals(12L, xp(record(1)).total)
    }

    @Test fun naturalGrowthCrossesEveryThresholdAndStopsAtEmperor() {
        val ranks = realmGroups.flatMap { it.ranks }
        for (rank in ranks.drop(1)) {
            val days = (rank.requiredXp - 10L) / 2
            assertEquals(rank.level - 1, xp(record(days - 1)).rank.level)
            val at = xp(record(days))
            assertEquals(rank, at.rank)
            assertEquals(0L, at.earned)
        }
        assertEquals(40, xp(record(130)).goal)
        assertEquals(300, xp(record(5455)).goal)
        val beyond = xp(record(6000))
        assertEquals(121, beyond.rank.level)
        assertEquals(null, beyond.goal)
        assertEquals(1f, beyond.fraction)
    }
}
