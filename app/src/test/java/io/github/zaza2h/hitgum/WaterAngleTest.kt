package io.github.zaza2h.hitgum.feature.home

import android.view.Surface
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterAngleTest {
    @Test fun smallSideTiltsFollowGravityInBothDirections() {
        for (sign in listOf(-1f, 1f)) {
            val angle = sign * 5f * kotlin.math.PI.toFloat() / 180f
            assertEquals(angle, waterAngle(-9f * sin(angle), 9f * cos(angle), 0, 0f), .001f)
        }
    }

    @Test fun reclinedGripKeepsWaterlineLevel() {
        val degree = kotlin.math.PI.toFloat() / 180f
        for (sign in listOf(-1f, 1f)) {
            assertEquals(0f, waterPitch(sign * 55f * degree), .001f)
            assertEquals(sign * 12f, waterPitch(sign * 90f * degree) / degree, .001f)
        }
    }

    private fun checkDown(x: Float, y: Float, dx: Float, dy: Float, rotation: Int = Surface.ROTATION_0) {
        val angle = waterAngle(x, y, rotation, 0f)
        assertEquals(dx, sin(angle), .001f)
        assertEquals(dy, cos(angle), .001f)
    }

    @Test fun waterFallsTowardsLowerEdge() {
        checkDown(0f, 9f, 0f, 1f)
        checkDown(0f, -9f, 0f, -1f)
        checkDown(9f, 0f, -1f, 0f)
        checkDown(-9f, 0f, 1f, 0f)
        checkDown(6f, 8f, -.6f, .8f)
        checkDown(-6f, -8f, .6f, -.8f)
    }

    @Test fun accountsForScreenRotation() {
        checkDown(9f, 0f, 0f, 1f, Surface.ROTATION_90)
        checkDown(0f, -9f, 0f, 1f, Surface.ROTATION_180)
        checkDown(-9f, 0f, 0f, 1f, Surface.ROTATION_270)
    }

    @Test fun flatPhoneKeepsLastDirectionAndInversionTakesShortPath() {
        assertEquals(1.3f, waterAngle(.1f, -.1f, 0, 1.3f), 0f)
        assertEquals(3.115f, smoothAngle(3.1f, -3.1f, 0f, .02f), .001f)
    }

    @Test fun crossingHorizontalDoesNotFlipTheWaterline() {
        val degree = kotlin.math.PI.toFloat() / 180f
        for (side in listOf(-1f, 1f)) {
            var roll = 0f
            for (angle in (0..105) + (105 downTo 0)) {
                val y = 9.81f * cos(angle * degree)
                val z = side * 9.81f * sin(angle * degree)
                val target = waterAngle(0f, y, 0, roll)
                roll = smoothAngle(roll, target, kotlin.math.atan2(z, kotlin.math.abs(y)), .02f)
                assertEquals(0f, roll, .001f)
            }
        }
    }

    @Test fun invertedDirectionReturnsGraduallyAfterLeavingHorizontal() {
        val degree = kotlin.math.PI.toFloat() / 180f
        for (fps in listOf(30, 60, 120)) {
            var roll = 0f
            repeat(fps * 2) {
                val next = smoothAngle(roll, 180f * degree, 45f * degree, 1f / fps)
                org.junit.Assert.assertTrue(kotlin.math.abs(next - roll) <= 180f * degree / fps + .00001f)
                roll = next
            }
            assertEquals(-1f, cos(roll), .001f)
        }
    }
}
