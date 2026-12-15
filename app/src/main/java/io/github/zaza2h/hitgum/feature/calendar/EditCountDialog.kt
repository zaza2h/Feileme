package io.github.zaza2h.hitgum.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.RecordType
import java.time.LocalDate

@Composable
internal fun EditCountDialog(
    type: RecordType, date: LocalDate, today: LocalDate, original: Int, enabled: Boolean,
    onDismiss: () -> Unit, onSave: (Int) -> Unit
) {
    var count by rememberSaveable(type, date, original) { mutableIntStateOf(original) }
    val delta = count - original
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RecordIcon(type)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.edit_record_count, recordLabel(type)),
                    Modifier.semantics { heading() }, style = typography.headlineSmall,
                    color = colors.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (date == today) stringResource(R.string.edit_date_today, date.monthValue, date.dayOfMonth)
                    else stringResource(R.string.edit_date_other, date.year, date.monthValue, date.dayOfMonth),
                    style = typography.bodyMedium, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Row(Modifier.widthIn(max = 248.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StepButton(increase = false, enabled = count > 0) { if (count > 0) count-- }
                    val spoken = stringResource(R.string.record_count, count)
                    BoxWithConstraints(
                        Modifier.weight(1f).clipToBounds().clearAndSetSemantics {
                            contentDescription = spoken
                            liveRegion = LiveRegionMode.Polite
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        AnimatedContent(
                            targetState = count,
                            transitionSpec = {
                                val direction = if (targetState > initialState) 1 else -1
                                slideInVertically(tween(160)) { direction * it } togetherWith
                                    slideOutVertically(tween(160)) { -direction * it }
                            },
                            label = "Record count"
                        ) { value ->
                            val digits = value.toString()
                            val font = with(density) {
                                minOf(36.sp.toDp(), maxWidth / (digits.length * .65f)).toSp()
                            }
                            Text(digits, style = typography.displaySmall, fontSize = font,
                                color = colors.onSurface, maxLines = 1)
                        }
                    }
                    StepButton(increase = true, enabled = count < Int.MAX_VALUE) { count++ }
                }
                Text(stringResource(R.string.record_unit), style = typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                val hint = when {
                    delta < 0 -> stringResource(R.string.record_decrease_hint, -delta)
                    delta > 0 -> stringResource(R.string.record_increase_hint, delta)
                    else -> ""
                }
                Box(Modifier.height(with(LocalDensity.current) { typography.bodyMedium.lineHeight.toDp() + 4.dp }),
                    contentAlignment = Alignment.Center) {
                    Text(hint, style = typography.bodyMedium, maxLines = 1,
                        color = if (delta < 0) colors.error else colors.primary)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = {
            Button(enabled = enabled && delta != 0, onClick = { onSave(delta) }) {
                Text(stringResource(R.string.record_save))
            }
        }
    )
}

@Composable
private fun StepButton(increase: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (increase) R.string.increase_record else R.string.decrease_record)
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
