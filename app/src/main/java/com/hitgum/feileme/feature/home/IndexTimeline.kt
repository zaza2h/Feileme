package com.hitgum.feileme.feature.home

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
internal fun IndexTimeline(bands: List<IndexBand>) {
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
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionHeading(stringResource(R.string.record_index_timeline), Modifier.weight(1f))
            Text(stringResource(R.string.record_index_value, bands.sumOf { it.scoreTenths } / 10.0),
                style = MaterialTheme.typography.titleLarge, color = colors.primary)
        }
        if (bands.isEmpty()) {
            Text(stringResource(R.string.record_index_empty), color = colors.onSurfaceVariant)
        }
        bands.forEachIndexed { position, band ->
            val strength = 1f - band.youngestDays / 180f
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                    .drawBehind {
                        val node = Offset(8.dp.toPx(), center.y)
                        val line = colors.primary.copy(alpha = .32f * strength)
                        val radius = 5.dp.toPx()
                        if (position > 0) drawLine(line, node.copy(y = 0f), node.copy(y = node.y - radius), 2.dp.toPx())
                        if (position < bands.lastIndex) drawLine(line, node.copy(y = node.y + radius), node.copy(y = size.height), 2.dp.toPx())
                        drawCircle(colors.primary, radius, node, alpha = strength)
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
