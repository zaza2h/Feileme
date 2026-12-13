package io.github.zaza2h.hitgum.feature.home

import android.animation.ValueAnimator
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Duration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

internal fun reachedWeek(elapsed: Duration) = elapsed >= Duration.ofDays(7)

@Composable
internal fun WeekFireworks(recordId: Long, modifier: Modifier) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val progress = remember(recordId) { Animatable(0f) }
    val playing = remember(recordId) { mutableStateOf(false) }
    LaunchedEffect(recordId, lifecycle) {
        val prefs = context.getSharedPreferences("orb_milestones", Context.MODE_PRIVATE)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (prefs.getLong("week", -1L) == recordId) return@repeatOnLifecycle
            delay(300)
            prefs.edit().putLong("week", recordId).apply()
            if (ValueAnimator.areAnimatorsEnabled()) {
                playing.value = true
                try {
                    progress.animateTo(1f, tween(2400, easing = LinearEasing))
                } finally {
                    playing.value = false
                }
            }
        }
    }

    if (!playing.value) return
    // Each burst alternates two hues, independent of wallpaper-derived theme colors.
    val dark = MaterialTheme.colorScheme.surface.luminance() < .4f
    val palette = remember(dark) {
        if (dark) listOf(
            Color(0xFFFF647D), Color(0xFFFFAF45),
            Color(0xFF38F5C0), Color(0xFF47CDFF),
            Color(0xFFFF80E0), Color(0xFFFFE45A)
        ) else listOf(
            Color(0xFFE5234D), Color(0xFFFF8500),
            Color(0xFF00A574), Color(0xFF009AE8),
            Color(0xFFCB16AF), Color(0xFFFFB000)
        )
    }
    Canvas(modifier) {
        val time = progress.value
        if (time <= 0f || time >= 1f) return@Canvas
        val d = size.minDimension
        repeat(3) { burst ->
            val t = (time - burst * .19f) / .62f
            if (t <= 0f || t >= 1f) return@repeat
            val origin = when (burst) {
                0 -> Offset(.15f, .12f)
                1 -> Offset(.84f, .15f)
                else -> Offset(.52f, .01f)
            } * d
            val travel = 1f - (1f - t) * (1f - t)
            val fall = Offset(0f, d * .18f * t * t)
            for (i in 0 until 32) {
                val angle = i * PI / 16 + burst * .41
                val ray = Offset(cos(angle).toFloat(), sin(angle).toFloat()) *
                    (d * (.18f + (i * 7 % 11) * .014f))
                val tip = origin + ray * travel + fall
                val color = palette[burst * 2 + i % 2]
                val alpha = ((1f - t) * 2.3f).coerceAtMost(1f)
                val tail = tip - ray * minOf(travel, .38f * (1f - t))
                drawLine(color, tail, tip, 7.dp.toPx(), cap = StrokeCap.Round, alpha = alpha * .2f)
                drawLine(color, tail, tip, 3.dp.toPx(), cap = StrokeCap.Round, alpha = alpha)
                drawCircle(color, 2.8.dp.toPx(), tip, alpha = alpha)
                drawCircle(Color.White, 1.2.dp.toPx(), tip, alpha = alpha)
            }
        }
    }
}
