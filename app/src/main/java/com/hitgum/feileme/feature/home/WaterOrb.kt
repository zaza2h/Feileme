package com.hitgum.feileme.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hitgum.feileme.BuildConfig
import java.time.Duration
import kotlin.math.*

internal const val Grid = 40

private val axis = FloatArray(Grid) { (2f * it + 1f) / Grid - 1f }
private val depths = FloatArray(Grid * Grid) {
    val x = axis[it / Grid]
    val y = axis[it % Grid]
    sqrt(max(0f, 1f - x*x - y*y))
}

private class TimelinePaths {
    val outline = Path()
    val water = Path()
    val surface = Path()
}

// Bubble paths stay in screen coordinates. Only the water mask follows gravity.
internal fun bubbleCell(index: Int, phase: Float): Int {
    val col = Grid / 2 + (index - 2) * 6
    val x = (2f * col + 1f) / Grid - 1f
    val firstRow = ceil((1f - sqrt(1f - x * x)) * Grid / 2f - .5f).toInt()
    val progress = (phase * (2 + index % 2) + index * .37f) % 1f
    val row = Grid - 1 - firstRow - (progress * (Grid - 2 * firstRow)).toInt()
    return col * Grid + row
}

internal const val DefaultFillHours = 72

internal fun waterFill(elapsed: Duration?, fillHours: Int = DefaultFillHours): Float =
    elapsed?.let { (it.seconds / (fillHours * 3600f)).coerceIn(0f, 1f) } ?: 1f

// Angle of physical down from the canvas +Y axis, positive towards +X.
internal fun waterAngle(x: Float, y: Float, rotation: Int, previous: Float): Float {
    // A nearly flat phone has no reliable in-plane direction.
    if (x * x + y * y < 1f) return previous
    return when (rotation) {
        Surface.ROTATION_90 -> atan2(y, x)
        Surface.ROTATION_180 -> atan2(x, -y)
        Surface.ROTATION_270 -> atan2(-y, -x)
        else -> atan2(-x, y)
    }
}

// Keep the waterline edge-on while reading. Reserve a subtle ellipse for
// a nearly horizontal display, even when the phone is lying on a table.
internal fun waterPitch(elevation: Float): Float {
    val degree = PI.toFloat() / 180f
    val t = ((abs(elevation) / degree - 55f) / 35f).coerceIn(0f, 1f)
    return sign(elevation) * 12f * degree * t * t * (3f - 2f * t)
}

internal fun smoothAngle(current: Float, target: Float, elevation: Float, seconds: Float): Float {
    // Near horizontal, tiny changes in projected gravity can reverse atan2.
    // Hold the last reliable direction and ease back in as the screen rises.
    val degrees = abs(elevation) * (180f / PI.toFloat())
    val t = ((70f - degrees) / 15f).coerceIn(0f, 1f)
    val confidence = t * t * (3f - 2f * t)
    val dt = seconds.coerceIn(0f, .05f)
    val delta = target - current
    val step = (1f - exp(-10f * dt)) * atan2(sin(delta), cos(delta))
    val limit = PI.toFloat() * dt
    return current + confidence * step.coerceIn(-limit, limit)
}

// Only the expanded timeline hides both the bubbles and the moving reflection.
internal fun needsOrbMotion(selected: Boolean, flat: Float, level: Float): Boolean =
    selected && (flat < 1f || (level > 0f && level < 1f))

@Composable
internal fun WaterOrb(fill: Float, modifier: Modifier = Modifier, flat: Float = 0f, selected: Boolean = true) {
    val ink = MaterialTheme.colorScheme.primary
    val empty = ink.copy(alpha = .17f)
    val level by animateFloatAsState(fill, tween(800), label = "Water level")
    val moving = needsOrbMotion(selected, flat, level)
    val view = LocalView.current
    var active by remember { mutableStateOf(false) }
    val motion = remember { WaterMotion() }
    if (moving && !LocalInspectionMode.current) {
        LifecycleResumeEffect(view) {
            val sensors = view.context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val movement = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
                ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                var rotation: Int? = null
                private var tilt = 0f
                private var lastGravity = 0L
                private var baseline = 0f
                private var lastSample = 0L
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
                    if (event.sensor == movement && rotation == displayRotation) {
                        val lateral = when (displayRotation) {
                            Surface.ROTATION_90 -> -y
                            Surface.ROTATION_180 -> -x
                            Surface.ROTATION_270 -> y
                            else -> x
                        }
                        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                            // Remove steady gravity on devices without linear acceleration.
                            val dt = (event.timestamp - lastSample) / 1e9f
                            baseline += (lateral - baseline) * (1f - exp(-6f * dt))
                            lastSample = event.timestamp
                            motion.shake(lateral - baseline)
                        } else {
                            motion.shake(lateral)
                        }
                    }
                    if (event.sensor != gravity) return
                    if (rotation != displayRotation) lastSample = 0L
                    val magnitude = hypot(x, y)
                    if (hypot(magnitude, z) < 1f) return
                    val elevation = atan2(z, magnitude)
                    val target = waterAngle(x, y, displayRotation, tilt)
                    tilt = when {
                        rotation == displayRotation ->
                            smoothAngle(tilt, target, elevation, (event.timestamp - lastGravity) / 1e9f)
                        abs(elevation) >= Math.toRadians(70.0) -> 0f
                        else -> target
                    }
                    lastGravity = event.timestamp
                    motion.aim(tilt, waterPitch(elevation), rotation != displayRotation)
                    rotation = displayRotation
                }
            }
            active = ValueAnimator.areAnimatorsEnabled()
            if (active && gravity != null) {
                sensors.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_GAME)
                if (movement != null && movement != gravity) {
                    sensors.registerListener(listener, movement, SensorManager.SENSOR_DELAY_GAME)
                }
            }
            onPauseOrDispose {
                active = false
                sensors.unregisterListener(listener)
            }
        }
    }
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = withInfiniteAnimationFrameNanos { it }
        var drawnAt = last
        while (true) {
            val now = withInfiniteAnimationFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceIn(0f, .08f)
            motion.advance(dt)
            // Keep sensor integration at display rate. Only throttle redraws at rest.
            if (!motion.settled || now - drawnAt >= 32_000_000L) {
                phase = (phase + (now - drawnAt) / 12_000_000_000f) % 1f
                drawnAt = now
            }
            last = now
        }
    }

    val dots = remember { if (BuildConfig.GPU_WATER_ORB) WaterDots() else null }
    val bubbles = remember { IntArray(5) }
    val paths = remember { lazy { TimelinePaths() } }
    Canvas(modifier) {
        val f = level.coerceIn(0f, 1f)
        val radius = size.minDimension / 2f
        val pitch = size.minDimension / Grid
        val t = phase
        val angle = t * 2f * PI.toFloat()
        val downX = sin(motion.roll)
        val downY = cos(motion.roll)
        val elevation = motion.pitch.coerceIn(-1.5707963f, 1.5707963f)
        val inPlane = cos(elevation)
        val towardBack = sin(elevation)
        val height = waterPlane(f)
        val freedom = min(1f, min(f, 1f - f) * 14f) * inPlane
        val wave = .32f * tanh(motion.slosh / .32f) * freedom * downY
        val amplitude = freedom * motion.swell * .075f + abs(wave) * .16f
        fun surfaceAt(x: Float) = height + wave * sin(x * 1.5707963f) + amplitude * (
            .82f * sin(x * 4.4f + angle * 3) + .38f * sin(x * 7.4f - angle * 2)
        )

        if (flat > 0f) {
            // Project each circular slice onto the small timeline icon. At
            // steep pitch both boundaries of the liquid can be visible.
            val outline = paths.value.outline.apply { reset(); addOval(Rect(center, radius)) }
            val water = paths.value.water.apply { reset() }
            val surface = paths.value.surface.apply { reset() }
            val span = sqrt(max(0f, 1f - height * height))
            val extent = if (height <= 0f) 1f else span
            fun edge(x: Float, front: Boolean, cap: Boolean): Float {
                val r = sqrt(max(0f, 1f - x * x))
                val h = surfaceAt(x).coerceIn(-r, r)
                val sign = if (front) 1f else -1f
                if (cap && h <= sign * r * inPlane) return sign * r
                return h * inPlane + sign * abs(towardBack) * sqrt(max(0f, r * r - h * h))
            }
            fun trace(path: Path, width: Float, cap: Boolean) {
                for (i in -Grid..Grid) {
                    val x = i * width / Grid
                    val y = edge(x, false, cap)
                    if (i == -Grid) path.moveTo(x * radius, y * radius)
                    else path.lineTo(x * radius, y * radius)
                }
                for (i in Grid downTo -Grid) {
                    val x = i * width / Grid
                    path.lineTo(x * radius, edge(x, true, cap) * radius)
                }
                path.close()
                path.translate(center)
            }
            trace(water, extent, true)
            trace(surface, span, false)
            drawCircle(empty, alpha = flat)
            rotate(-Math.toDegrees(motion.roll.toDouble()).toFloat()) {
                clipPath(outline) {
                    drawPath(water, ink, alpha = flat)
                    drawPath(surface, ink, alpha = .58f * flat)
                }
            }
        }
        if (flat >= 1f) return@Canvas

        for (i in bubbles.indices) {
            bubbles[i] = bubbleCell(i, t)
        }

        // A fixed soft light plus an overhead reflection that follows gravity.
        val lightX = -.34f - .28f * downX * inPlane
        val lightY = -.22f - .28f * downY * inPlane
        val lightZ = .82f + .28f * towardBack
        val lightLength = sqrt(lightX * lightX + lightY * lightY + lightZ * lightZ)

        if (dots != null && dots.draw(
                this, ink, pitch, f, flat, downX, downY, inPlane, towardBack,
                height, wave, amplitude, angle,
                lightX / lightLength, lightY / lightLength, lightZ / lightLength, bubbles
            )) return@Canvas

        // Fixed screen-space dots sample the length of each viewing ray
        // below the water plane. The two intersections form an ellipse.
        // Beyond this band even the largest wave cannot change the coverage.
        val displacement = abs(wave) + 1.2f * abs(amplitude) + 1e-6f
        for (col in 0 until Grid) {
            val x = axis[col]
            for (row in 0 until Grid) {
                val y = axis[row]
                val z = depths[col * Grid + row]
                if (z <= 0f) continue
                val wet = if (f == 0f || f == 1f) f else {
                    val down = (x * downX + y * downY) * inPlane
                    val halfWidth = max(1f / Grid, abs(towardBack) * z)
                    val limit = displacement + halfWidth
                    when {
                        down - height >= limit -> 1f
                        down - height <= -limit -> 0f
                        else -> {
                            val depth = down - surfaceAt(x * downY - y * downX)
                            (.5f + depth / (2f * halfWidth)).coerceIn(0f, 1f)
                        }
                    }
                }
                val surface = 4f * wet * (1f - wet)
                val light = max(0f, (lightX * x + lightY * y + lightZ * z) / lightLength)
                val glint = light.pow(18)
                val shell = .11f + .16f * (1f - z) + .25f * glint
                val liquid = .73f + .26f * z - .28f * glint
                val opacity = if (f >= .1f && wet >= .95f && col * Grid + row in bubbles) .32f else
                    shell + (liquid - shell) * wet + (.15f + .07f * towardBack) * surface
                val dot = .26f + .12f * wet + .035f * z + .035f * surface + .2f * flat
                drawCircle(ink, pitch * dot, center + Offset(x, y) * radius,
                    alpha = opacity.coerceIn(0f, 1f) * (1f - flat))
            }
        }
    }
}
