package com.hitgum.feileme.feature.home

import kotlin.math.*

// Plane offset in a unit sphere. Invert the cap volume (2 - 3h + h³) / 4.
internal fun waterPlane(fill: Float): Float =
    2f * sin(asin(1f - 2f * fill.coerceIn(0f, 1f)) / 3f)

// A damped surface normal. Integrate in short steps so a slow frame cannot
// inject energy. Roll wraps around, pitch is measured out of the display.
internal class WaterMotion {
    var roll = 0f
        private set
    var pitch = 0f
        private set
    var swell = 0f
        private set
    var slosh = 0f
        private set
    private var sloshSpeed = 0f
    private var drive = 0f

    // Positive acceleration to the right raises the left side of the water.
    fun shake(acceleration: Float) {
        drive = sign(acceleration) * (abs(acceleration) - .45f).coerceIn(0f, 7f)
    }

    private var rollSpeed = 0f
    private var pitchSpeed = 0f
    private var targetRoll = 0f
    private var targetPitch = 0f

    fun aim(angle: Float, elevation: Float, reset: Boolean) {
        targetRoll = angle
        targetPitch = elevation
        if (reset) {
            roll = angle
            pitch = elevation
            rollSpeed = 0f
            pitchSpeed = 0f
            swell = 0f
            slosh = 0f
            sloshSpeed = 0f
            drive = 0f
        }
    }

    val settled: Boolean
        get() = swell < .01f && abs(slosh) < .003f && abs(sloshSpeed) < .03f &&
            abs(drive) < .01f && abs(rollSpeed) < .04f && abs(pitchSpeed) < .04f

    fun advance(seconds: Float) {
        val time = seconds.coerceIn(0f, .08f)
        val steps = max(1, ceil(time * 120f).toInt())
        val dt = time / steps
        repeat(steps) {
            // First standing wave mode, independent of the static roll tolerance.
            sloshSpeed += (9f * drive - 126f * slosh - 5.6f * sloshSpeed) * dt
            slosh += sloshSpeed * dt
            drive *= exp(-10f * dt)
            val delta = targetRoll - roll
            rollSpeed += (165f * atan2(sin(delta), cos(delta)) - 14f * rollSpeed) * dt
            pitchSpeed += (165f * (targetPitch - pitch) - 14f * pitchSpeed) * dt
            roll += rollSpeed * dt
            pitch += pitchSpeed * dt
            val speed = hypot(rollSpeed * cos(pitch), pitchSpeed)
            swell = max(swell * exp(-3.6f * dt), min(1f, speed * .16f))
        }
    }
}
