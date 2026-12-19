package io.github.zaza2h.hitgum.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun StepNumber(number: Int, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        AnimatedContent(
            targetState = number,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                slideInVertically(tween(160)) { direction * it } togetherWith
                    slideOutVertically(tween(160)) { -direction * it }
            },
            label = "Step number"
        ) { value ->
            val digits = value.toString()
            val font = with(density) {
                minOf(36.sp.toDp(), maxWidth / (digits.length * .65f)).toSp()
            }
            Text(digits, style = MaterialTheme.typography.displaySmall, fontSize = font,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
internal fun StepButton(increase: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }
    ) {
        val tint = LocalContentColor.current
        Canvas(Modifier.size(24.dp)) {
            val half = Offset(7.dp.toPx(), 0f)
            drawLine(tint, center - half, center + half, 2.dp.toPx(), StrokeCap.Round)
            if (increase) {
                val vertical = Offset(0f, half.x)
                drawLine(tint, center - vertical, center + vertical, 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
