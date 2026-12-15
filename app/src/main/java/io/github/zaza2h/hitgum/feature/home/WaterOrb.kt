package io.github.zaza2h.hitgum.feature.home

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Duration
import kotlin.math.*

private const val Grid = 40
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

internal fun smoothAngle(current: Float, target: Float): Float {
    val delta = target - current
    return current + .18f * atan2(sin(delta), cos(delta))
}

@Composable
internal fun WaterOrb(fill: Float, modifier: Modifier = Modifier, flat: Float = 0f) {
    val ink = MaterialTheme.colorScheme.primary
    val empty = ink.copy(alpha = .17f)
    val level by animateFloatAsState(fill, tween(800), label = "Water level")
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    var active by remember { mutableStateOf(false) }
    var tilt by remember { mutableFloatStateOf(0f) }
    if (!LocalInspectionMode.current) {
        DisposableEffect(lifecycle, view) {
            val sensors = view.context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                private var rotation: Int? = null
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y) = event.values
                    val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
                    val target = waterAngle(x, y, displayRotation, tilt)
                    tilt = if (rotation == displayRotation) smoothAngle(tilt, target) else target
                    rotation = displayRotation
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        active = ValueAnimator.areAnimatorsEnabled()
                        if (active && gravity != null) {
                            sensors.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_GAME)
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        active = false
                        sensors.unregisterListener(listener)
                    }
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                sensors.unregisterListener(listener)
            }
        }
    }
    val phase = if (active) {
        rememberInfiniteTransition(label = "Water").animateFloat(
            0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "Ripple"
        )
    } else null

    Canvas(modifier) {
        val f = level
        val pitch = size.minDimension / Grid
        val t = phase?.value ?: 0f
        val angle = t * 2f * PI.toFloat()
        val downX = sin(tilt)
        val downY = cos(tilt)
        val height = (.5f - f) * Grid
        val amplitude = min(1f, min(f, 1f - f) * 12) * (1f - .25f * flat)
        fun surfaceAt(x: Float) = height + amplitude * (
            .82f * sin(x * .22f + angle * 3) + .38f * sin(x * .37f - angle * 2)
        )
        if (flat > 0f) {
            val radius = size.minDimension / 2
            val outline = Path().apply { addOval(Rect(center, radius)) }
            val water = Path().apply {
                moveTo(-radius, radius)
                for (i in -Grid..Grid) {
                    val x = i * .5f
                    lineTo(x * pitch, surfaceAt(x) * pitch)
                }
                lineTo(radius, radius)
                close()
                translate(center)
            }
            drawCircle(empty.copy(alpha = empty.alpha * flat))
            rotate(-Math.toDegrees(tilt.toDouble()).toFloat()) {
                clipPath(outline) { drawPath(water, ink, alpha = flat) }
            }
        }
        if (flat >= 1f) return@Canvas
        for (col in 0 until Grid) {
            val x = col + .5f - Grid / 2
            for (row in 0 until Grid) {
                val y = row + .5f - Grid / 2
                if (x*x + y*y > (Grid * Grid / 4f)) continue
                // Keep the dot grid fixed. Sample the liquid in gravity-aligned coordinates.
                val across = x * downY - y * downX
                val down = x * downX + y * downY
                val distance = down - height
                val depth = if (abs(distance) < 2f) {
                    down - surfaceAt(across)
                } else distance
                val wet = when (f) {
                    0f -> 0f
                    1f -> 1f
                    else -> (depth + .5f).coerceIn(0f, 1f)
                }
                val lane = (across + Grid / 2).toInt()
                val bubble = lane % 9 == 5 && depth > 1 && f > .1f &&
                    abs(down - (20f - 42f * ((t * 2 + lane * .173f) % 1f))) < .55f
                val color = when {
                    bubble -> ink.copy(alpha = .36f)
                    wet == 1f -> ink
                    wet == 0f -> empty
                    else -> ink.copy(alpha = .17f + .83f * wet)
                }
                drawCircle(color, pitch * (.29f + .1f * wet + .2f * flat),
                    center + Offset(x * pitch, y * pitch), alpha = 1f - flat)
            }
        }
    }
}
