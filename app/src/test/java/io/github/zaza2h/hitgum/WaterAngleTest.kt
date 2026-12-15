package io.github.zaza2h.hitgum.feature.home

import android.view.Surface
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterAngleTest {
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
        assertEquals(3.115f, smoothAngle(3.1f, -3.1f), .001f)
    }
}
