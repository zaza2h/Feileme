package com.hitgum.feileme.feature.timer

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hitgum.feileme.BuildConfig
import com.hitgum.feileme.data.Stopwatch
import com.hitgum.feileme.data.timerText
import kotlin.math.*

private val startTimeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun TimerDial(timer: Stopwatch?, frozenMs: Long? = null) {
    val running = timer?.running == true
    var visible by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        visible = true
        onPauseOrDispose { visible = false }
    }
    val time = remember(timer, frozenMs) {
        mutableLongStateOf(frozenMs ?: timer?.elapsed(SystemClock.elapsedRealtime()) ?: 0)
    }
    LaunchedEffect(timer, visible, frozenMs) {
        if (visible && timer != null && running && frozenMs == null) {
            while (true) withFrameMillis { time.longValue = timer.elapsed(SystemClock.elapsedRealtime()) }
        }
    }
    val amplitude = animateFloatAsState(if (running) 1f else 0f, tween(350), label = "计时波幅")
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.primaryContainer
    val face = remember { Path() }
    val remaining = remember { Path() }
    val progress = remember { Path() }
    Box(Modifier.widthIn(max = 332.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(12.dp)) {
            // Keep the wave at normal speed to avoid rapid flashing in the accelerated preview.
            val ms = time.longValue / BuildConfig.TIMER_RATE
            val firstLap = ms / 60000 % 2 == 0L
            val head = (ms % 60000) / 60000f
            val wave = amplitude.value * 4.dp.toPx()
            val phase = (ms % 1800) / 1800.0 * 2 * PI
            val stroke = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val radius = size.minDimension / 2 - 10.dp.toPx()
            face.rewind()
            // Both arcs use the same phase. Swapping colors at 12 o'clock leaves the full ring intact.
            fun segment(path: Path, from: Float, to: Float) {
                path.rewind()
                if (to <= from) return
                val steps = ceil(360 * (to - from)).toInt()
                for (i in 0..steps) {
                    val angle = (from + (to - from) * i / steps) * 2 * PI
                    val r = radius + wave * sin(14 * angle - phase)
                    val x = center.x + (r * sin(angle)).toFloat()
                    val y = center.y - (r * cos(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    if (i == 0 && from == 0f) face.moveTo(x, y) else face.lineTo(x, y)
                }
            }
            segment(progress, 0f, head)
            segment(remaining, head, 1f)
            face.close()
            drawPath(face, primary.copy(alpha = .065f))
            drawPath(remaining, if (firstLap) track else primary, style = stroke)
            drawPath(progress, if (firstLap) primary else track, style = stroke)
        }
        Column(Modifier.fillMaxWidth(.69f), horizontalAlignment = Alignment.CenterHorizontally) {
            val seconds by remember(time) { derivedStateOf { time.longValue / 1000 } }
            val text = remember(seconds) { timerText(seconds * 1000) }
            val status = when {
                timer == null -> "准备计时"
                running -> "计时中"
                else -> "已暂停"
            }
            val accent = when {
                timer == null -> MaterialTheme.colorScheme.onSurfaceVariant
                running -> primary
                else -> MaterialTheme.colorScheme.tertiary
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Spacer(Modifier.size(8.dp).background(accent, CircleShape))
                Text(status, style = MaterialTheme.typography.labelLarge, color = accent)
            }
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val size = with(LocalDensity.current) { (maxWidth / 3.58f).toSp() }
                val main = MaterialTheme.typography.displayLarge.copy(
                    fontSize = size, lineHeight = size * 1.1f,
                    fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"
                )
                val fraction = MaterialTheme.typography.titleLarge.copy(
                    fontSize = size * .49f, lineHeight = size * .49f, fontFeatureSettings = "tnum"
                )
                Row(Modifier.fitReading().clearAndSetSemantics { contentDescription = text }) {
                    Text(text, Modifier.alignByBaseline(), maxLines = 1, softWrap = false,
                        color = MaterialTheme.colorScheme.onSurface, style = main)
                    Fraction(time, fraction, Modifier.alignByBaseline())
                }
            }
            if (timer != null) {
                val start = remember(timer.started) {
                    Instant.ofEpochMilli(timer.started).atZone(ZoneId.systemDefault()).format(startTimeFormat)
                }
                Spacer(Modifier.height(8.dp))
                Text("开始于 $start", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// Measure both parts without a width limit so neither can wrap or lose its final digit.
private fun Modifier.fitReading() = layout { measurable, constraints ->
    val row = measurable.measure(Constraints())
    val width = constraints.maxWidth
    val scale = minOf(1f, width.toFloat() / row.width.coerceAtLeast(1))
    val height = ceil(row.height * scale).toInt()
    layout(width, height) {
        row.placeWithLayer((width - row.width) / 2, (height - row.height) / 2) {
            scaleX = scale
            scaleY = scale
        }
    }
}

private val hundredths = List(100) { "." + it.toString().padStart(2, '0') }

@Composable
private fun Fraction(time: LongState, style: TextStyle, modifier: Modifier) {
    Text(hundredths[(time.longValue / 10 % 100).toInt()], modifier, maxLines = 1, softWrap = false,
        style = style,
        color = MaterialTheme.colorScheme.primary)
}
