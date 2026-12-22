package com.hitgum.feileme.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterMotionTest {
    @Test fun redrawThrottleStopsDuringMotionAndReturnsAfterSettling() {
        val motion = WaterMotion()
        assertTrue(motion.settled)
        motion.shake(4f)
        assertTrue(!motion.settled)
        motion.aim(.6f, .4f, false)
        motion.advance(1f / 60)
        assertTrue(!motion.settled)
        repeat(240) { motion.advance(1f / 60) }
        assertTrue(motion.settled)
    }

    @Test fun motionRunsOnlyForVisibleAnimatedWater() {
        for (level in listOf(0f, .5f, 1f)) {
            assertEquals(false, needsOrbMotion(false, 0f, level))
            assertEquals(false, needsOrbMotion(false, 1f, level))
            assertTrue(needsOrbMotion(true, 0f, level))
            assertTrue(needsOrbMotion(true, .99f, level))
            assertEquals(level == .5f, needsOrbMotion(true, 1f, level))
        }
    }

    @Test fun bubblesRiseInFixedColumnsFromTheLowerRim() {
        for (i in 0..4) {
            val speed = 2 + i % 2
            val start = (2f - i * .37f) / speed
            val cells = (0..99).map { bubbleCell(i, start + (it + .5f) / (100 * speed)) }
            assertTrue(cells.first() % 40 > 30)
            assertTrue(cells.last() % 40 < 10)
            cells.zipWithNext { a, b ->
                assertEquals(a / 40, b / 40)
                assertTrue(b % 40 <= a % 40)
            }
        }
    }

    @Test fun lateralShakeReboundsAndDecaysWithoutTiltingPhone() {
        for (fps in listOf(30, 60, 120)) {
            for (side in listOf(-1f, 1f)) {
                val motion = WaterMotion()
                repeat(fps / 10) {
                    motion.shake(side * 4f)
                    motion.advance(1f / fps)
                }
                assertTrue(side * motion.slosh > .07f)
                repeat(fps / 3) { motion.advance(1f / fps) }
                assertTrue(side * motion.slosh < 0f)
                repeat(2 * fps) { motion.advance(1f / fps) }
                assertEquals(0f, motion.slosh, .002f)
                assertEquals(0f, motion.roll, 0f)
            }
        }
    }

    @Test fun smallHandMovementsDoNotDriveWaves() {
        val motion = WaterMotion()
        repeat(60) {
            motion.shake(.35f)
            motion.advance(1f / 60)
        }
        assertEquals(0f, motion.slosh, 0f)
    }

    @Test fun capPreservesVolume() {
        for (percent in 0..100) {
            val f = percent / 100f
            val h = waterPlane(f)
            assertEquals(f, (2f - 3f * h + h * h * h) / 4f, .00001f)
        }
    }

    @Test fun surfaceLagsOvershootsAndSettles() {
        for (fps in listOf(30, 60, 120)) {
            val motion = WaterMotion()
            motion.aim(1f, .5f, reset = false)
            motion.advance(1f / fps)
            assertTrue(motion.roll in .001f.. .2f)
            repeat(fps / 3) { motion.advance(1f / fps) }
            assertTrue(motion.roll > 1f)
            assertTrue(motion.swell > 0f)
            repeat(2 * fps) { motion.advance(1f / fps) }
            assertEquals(1f, motion.roll, .001f)
            assertEquals(.5f, motion.pitch, .001f)
            assertTrue(motion.swell < .002f)
        }
    }

    @Test fun inversionCrossesTheShortArc() {
        val motion = WaterMotion()
        motion.aim(3.1f, 0f, reset = true)
        motion.aim(-3.1f, 0f, reset = false)
        repeat(60) { motion.advance(1f / 60) }
        assertEquals(3.183f, motion.roll, .001f)
    }
}
