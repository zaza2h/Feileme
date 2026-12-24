package com.hitgum.feileme.feature.home

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.recordIndexBands
import com.hitgum.feileme.data.IndexBand
import java.time.ZoneOffset
import com.hitgum.feileme.ui.components.SectionHeading
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.LocalDate
import java.time.ZoneId

internal const val TimelineOpenMillis = 800
internal const val TimelineStartMillis = 160
private const val NodeMillis = 280
private const val FirstNodeMillis = 205

// Keep the first rows distinct and fit a long history into the same transition.
private fun nodeStart(index: Int, lastIndex: Int): Float {
    val remaining = TimelineOpenMillis - FirstNodeMillis - NodeMillis - 4 * 45
    val tailStep = minOf(45f, remaining.toFloat() / (lastIndex - 4).coerceAtLeast(1))
    return FirstNodeMillis + minOf(index, 4) * 45 + (index - 4).coerceAtLeast(0) * tailStep
}

internal fun timelineBands(records: List<FeilemeRecord>, today: LocalDate, zone: ZoneId): List<IndexBand> {
    // Even at UTC+18, earlier instants cannot enter the 100-day window.
    val earliest = today.minusDays(99).atStartOfDay().toInstant(ZoneOffset.MAX)
    val dates = records.mapNotNull { if (it.time < earliest) null else it.local(zone).toLocalDate() }
    return recordIndexBands(dates, today)
}

@Composable
internal fun IndexTimeline(records: List<FeilemeRecord>, today: LocalDate, zone: ZoneId) {
    IndexTimeline(remember(records, today, zone) { timelineBands(records, today, zone) })
}

@Composable
internal fun IndexTimeline(bands: List<IndexBand>, millis: Float = TimelineOpenMillis.toFloat()) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val fits = scroll.maxValue == 0
    // A zero-range verticalScroll skips overscroll. Pass the whole drag to
    // the platform stretch effect without moving the content or adding space.
    val stretch = if (fits) {
        val effect = rememberOverscrollEffect()
        Modifier.overscroll(effect).scrollable(
            state = rememberScrollableState { 0f },
            orientation = Orientation.Vertical,
            overscrollEffect = effect
        )
    } else Modifier
    Column(
        Modifier.drawWithCache {
            val fadeHeight = 16.dp.toPx()
            val transparent = colors.surface.copy(alpha = 0f)
            val topFade = Brush.verticalGradient(
                colors = listOf(colors.surface, transparent),
                endY = fadeHeight
            )
            val bottomFade = Brush.verticalGradient(
                colors = listOf(transparent, colors.surface),
                startY = size.height - fadeHeight,
                endY = size.height
            )
            onDrawWithContent {
                drawContent()
                if (scroll.value > 0) {
                    drawRect(topFade, alpha = (scroll.value / fadeHeight).coerceAtMost(1f))
                }
                val remaining = scroll.maxValue - scroll.value
                if (remaining > 0) {
                    drawRect(bottomFade, alpha = (remaining / fadeHeight).coerceAtMost(1f))
                }
            }
        }.then(stretch).verticalScroll(scroll, enabled = !fits).padding(bottom = 16.dp)
    ) {
        val heading = ((millis - TimelineStartMillis) / 250f).coerceIn(0f, 1f)
        val headingMotion = Modifier.graphicsLayer {
            alpha = heading
            translationY = 12.dp.toPx() * (1f - LinearOutSlowInEasing.transform(heading))
        }
        Row(Modifier.fillMaxWidth().then(headingMotion).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionHeading(stringResource(R.string.record_index_timeline), Modifier.weight(1f))
            Text(stringResource(R.string.record_index_value, bands.sumOf { it.scoreTenths } / 10.0),
                style = MaterialTheme.typography.titleLarge, color = colors.primary)
        }
        if (bands.isEmpty()) {
            Text(stringResource(R.string.record_index_empty), headingMotion, color = colors.onSurfaceVariant)
        }
        bands.forEachIndexed { position, band ->
            val start = nodeStart(position, bands.lastIndex)
            val age = millis - start
            val fraction = (age / NodeMillis).coerceIn(0f, 1f)
            // Ease out with a small overshoot, then settle at the normal 5dp radius.
            val pop = (age / 210f).coerceIn(0f, 1f) - 1f
            val dotScale = 1f + pop * pop * (2.6f * pop + 1.6f)
            val strength = 1f - band.youngestDays / 180f
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                    .drawBehind {
                        val node = Offset(8.dp.toPx(), center.y)
                        val line = colors.primary.copy(alpha = .32f * strength)
                        val radius = 5.dp.toPx() * dotScale.coerceAtLeast(0f)
                        // Neighbouring half-lines meet halfway between their node start times.
                        if (position > 0) {
                            val span = start - nodeStart(position - 1, bands.lastIndex)
                            val fill = (1f + 2f * age / span).coerceIn(0f, 1f)
                            val end = minOf(center.y * fill, center.y - radius)
                            drawLine(line, node.copy(y = 0f), node.copy(y = end), 2.dp.toPx())
                        }
                        if (position < bands.lastIndex) {
                            val span = nodeStart(position + 1, bands.lastIndex) - start
                            val fill = (2f * age / span).coerceIn(0f, 1f)
                            val end = center.y * (1f + fill)
                            if (end > center.y + radius) {
                                drawLine(line, node.copy(y = center.y + radius), node.copy(y = end), 2.dp.toPx())
                            }
                        }
                        if (age > 0f) drawCircle(colors.primary, radius, node, alpha = strength)
                    }.graphicsLayer {
                        alpha = fraction
                        translationX = 16.dp.toPx() * (1f - LinearOutSlowInEasing.transform(fraction))
                    }.padding(start = 28.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.record_index_band, band.youngestDays, band.oldestDays),
                        style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.record_count, band.count),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Text(stringResource(R.string.record_index_contribution, band.scoreTenths / 10.0),
                    style = MaterialTheme.typography.titleMedium, color = colors.primary)
            }
        }
    }
}

@Preview(widthDp = 320, showBackground = true)
@Composable
private fun TimelinePreview() {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    FeilemeTheme(dynamicColor = false) {
        IndexTimeline(listOf(1L, 4L, 12L, 32L, 90L).map {
            FeilemeRecord(it, today.minusDays(it).atStartOfDay(zone).toInstant())
        }, today, zone)
    }
}
