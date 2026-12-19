package io.github.zaza2h.hitgum.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import kotlin.math.roundToInt

// Keep hue even when saturation or brightness reaches zero.
internal data class Hsv(val h: Float, val s: Float, val v: Float) {
    val rgb get() = android.graphics.Color.HSVToColor(floatArrayOf(h % 360f, s, v)) and 0xFFFFFF

    companion object {
        fun from(rgb: Int): Hsv {
            val parts = FloatArray(3)
            android.graphics.Color.colorToHSV(rgb, parts)
            return Hsv(parts[0], parts[1], parts[2])
        }
    }
}

@Composable
private fun Modifier.pick(onPick: (Float, Float) -> Unit): Modifier {
    val update by rememberUpdatedState(onPick)
    return pointerInput(Unit) {
        val inset = 12.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown()
            fun move(point: Offset) {
                update(
                    ((point.x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f),
                    ((point.y - inset) / (size.height - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)
                )
            }
            down.consume()
            move(down.position)
            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) break
                move(change.position)
                change.consume()
            } while (change.pressed)
        }
    }
}

private fun DrawScope.marker(x: Float, y: Float, color: Color) {
    val center = Offset(x, y)
    drawCircle(Color.Black.copy(alpha = .4f), 12.dp.toPx(), center)
    drawCircle(color, 10.dp.toPx(), center)
    drawCircle(Color.White, 9.dp.toPx(), center, style = Stroke(2.dp.toPx()))
}

@Composable
internal fun ColorPicker(hsv: Hsv, onChange: (Hsv) -> Unit) {
    val description = stringResource(R.string.accent_sv, (100 * hsv.s).roundToInt(), (100 * hsv.v).roundToInt())
    val actions = listOf(
        CustomAccessibilityAction(stringResource(R.string.accent_saturate)) {
            onChange(hsv.copy(s = (hsv.s + .05f).coerceAtMost(1f))); true
        },
        CustomAccessibilityAction(stringResource(R.string.accent_desaturate)) {
            onChange(hsv.copy(s = (hsv.s - .05f).coerceAtLeast(0f))); true
        },
        CustomAccessibilityAction(stringResource(R.string.accent_brighter)) {
            onChange(hsv.copy(v = (hsv.v + .05f).coerceAtMost(1f))); true
        },
        CustomAccessibilityAction(stringResource(R.string.accent_dimmer)) {
            onChange(hsv.copy(v = (hsv.v - .05f).coerceAtLeast(0f))); true
        }
    )
    val pure = Color.hsv(hsv.h, 1f, 1f)
    Canvas(
        Modifier.fillMaxWidth().height(148.dp)
            .semantics { contentDescription = description; customActions = actions }
            .pick { x, y -> onChange(hsv.copy(s = x, v = 1f - y)) }
    ) {
        val inset = 12.dp.toPx()
        val radius = CornerRadius(inset)
        drawRoundRect(Brush.horizontalGradient(listOf(Color.White, pure), inset, size.width - inset), cornerRadius = radius)
        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), inset, size.height - inset), cornerRadius = radius)
        marker(inset + hsv.s * (size.width - 2 * inset), inset + (1 - hsv.v) * (size.height - 2 * inset),
            Color.hsv(hsv.h, hsv.s, hsv.v))
    }
    val hue = stringResource(R.string.accent_hue)
    val rainbow = remember { (0..6).map { Color.hsv(it * 60f, 1f, 1f) } }
    Canvas(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = hue
                progressBarRangeInfo = ProgressBarRangeInfo(hsv.h, 0f..360f)
                setProgress { onChange(hsv.copy(h = it.coerceIn(0f, 360f))); true }
            }
            .pick { x, _ -> onChange(hsv.copy(h = x * 360)) }
    ) {
        val inset = 12.dp.toPx()
        val track = 16.dp.toPx()
        drawRoundRect(Brush.horizontalGradient(rainbow, inset, size.width - inset),
            Offset(0f, center.y - track / 2), Size(size.width, track), CornerRadius(track / 2))
        marker(inset + hsv.h / 360 * (size.width - 2 * inset), center.y, pure)
    }
}
