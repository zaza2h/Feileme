package io.github.zaza2h.hitgum.feature.home

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.completedGaps
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.time.Duration
import java.time.ZonedDateTime

@Composable
internal fun HomeScreen(
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
    records: List<DaymarkRecord> = emptyList(),
    now: ZonedDateTime = ZonedDateTime.now(),
    fillHours: Int = DefaultFillHours,
    recordEnabled: Boolean = true
) {
    val last = remember(records) { records.maxByOrNull { it.latestPossible }?.takeIf { it.exact } }
    val uncertain = last == null && records.isNotEmpty()
    val elapsed = last?.let { Duration.between(it.time, now.toInstant()).coerceAtLeast(Duration.ZERO) }
    val completed = remember(records) { longestCompletedGap(records) }
    val longest = maxOf(completed ?: Duration.ZERO, elapsed ?: Duration.ZERO)
    val fill = waterFill(elapsed, fillHours)
    val view = LocalView.current
    val diameter = (LocalConfiguration.current.screenHeightDp * .36f).coerceIn(156f, 296f).dp
    var expanded by remember { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    val progress = animateFloatAsState(if (expanded) 1f else 0f, tween(500), label = "Timeline").value
    val action = stringResource(if (expanded) R.string.collapse_timeline else R.string.expand_timeline)
    DaymarkScreen(
        stringResource(R.string.app_name), modifier,
        itemSpacing = 0.dp, bottomPadding = lerp(32.dp, 0.dp, progress)
    ) {
        item(key = "last-record", contentType = "overview") {
            Layout(modifier = Modifier.fillParentMaxHeight().fillMaxWidth(), content = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(lerp(20.dp, 4.dp, progress))
                ) {
                    Box(
                        Modifier.sizeIn(maxWidth = lerp(diameter, 96.dp, progress))
                            .fillMaxWidth().aspectRatio(1f)
                            .clip(CircleShape)
                            .semantics { contentDescription = action }
                            .clickable(role = Role.Button) { expanded = !expanded }
                    ) {
                        WaterOrb(fill, Modifier.matchParentSize(), flat = progress)
                        if (!expanded && last != null && elapsed != null && reachedWeek(elapsed)) {
                            WeekFireworks(last.id, Modifier.matchParentSize())
                        }
                    }
                    Text(
                        if (uncertain) "—" else stringResource(R.string.water_percent, (fill * 100).toInt()),
                        style = lerp(MaterialTheme.typography.displayLarge, MaterialTheme.typography.titleLarge, progress),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (progress < 1f) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val currentText = elapsed?.let { durationLabel(it) }
                            ?: stringResource(if (uncertain) R.string.entry_uncertain else R.string.no_records)
                        val bestText = if (elapsed == null && completed == null) "—" else durationLabel(longest, historical = true)
                        val fontScale = LocalConfiguration.current.fontScale
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp),
                            contentAlignment = Alignment.Center) {
                            if (maxWidth / fontScale < 312.dp) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    GapReading(currentText)
                                    GapReading(bestText, best = true)
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    GapReading(currentText, Modifier.weight(1f))
                                    GapReading(bestText, Modifier.weight(1f), best = true)
                                }
                            }
                        }
                        Spacer(Modifier.padding(top = 16.dp))
                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                onRecord()
                            },
                            enabled = recordEnabled && !expanded,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.record_now))
                        }
                    }
                }
                if (progress > .25f) IndexTimeline(records, now.toLocalDate(), now.zone)
            }) { children, constraints ->
                // The lazy item supplies the viewport as a minimum height. Allow tall
                // overviews to scroll, but give the timeline its own bounded viewport.
                val viewport = constraints.minHeight
                val loose = constraints.copy(minHeight = 0)
                val header = children.first().measure(loose)
                val overview = if (progress < 1f) children[1].measure(loose) else null
                val inset = 12.dp.roundToPx()
                val natural = header.height + (overview?.height ?: 0) + 2 * inset
                val top = inset + lerp(((viewport - natural) / 2).coerceAtLeast(0), 0, progress)
                val start = top + header.height + inset
                val height = maxOf(viewport, lerp(natural, viewport, progress))
                val list = if (progress > .25f) {
                    children.last().measure(Constraints.fixed(constraints.maxWidth,
                        (height - start).coerceAtLeast(80.dp.roundToPx())))
                } else null
                layout(constraints.maxWidth, maxOf(height, start + (list?.height ?: 0))) {
                    header.placeRelative((constraints.maxWidth - header.width) / 2, top)
                    if (progress < .35f) {
                        overview?.placeRelativeWithLayer(0, top + header.height) {
                            alpha = 1f - progress / .35f
                            translationY = progress * 64.dp.toPx()
                        }
                    }
                    list?.placeRelativeWithLayer(0, start) {
                        alpha = (progress - .25f) / .75f
                        translationY = (1f - progress) * 32.dp.toPx()
                    }
                }
            }
        }
    }
}

@Composable
private fun GapReading(value: String, modifier: Modifier = Modifier, best: Boolean = false) {
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (best) {
                Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                stringResource(if (best) R.string.longest_gap else R.string.since_last_record),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val unitColor = MaterialTheme.colorScheme.onSurfaceVariant
        val reading = remember(value, unitColor) {
            buildAnnotatedString {
                append(value)
                if (value.any(Char::isDigit)) {
                    val unit = SpanStyle(color = unitColor, fontSize = 13.sp)
                    value.forEachIndexed { index, char ->
                        if (!char.isDigit()) addStyle(unit, index, index + 1)
                    }
                }
            }
        }
        Text(reading, style = MaterialTheme.typography.titleLarge,
            fontSize = if (value.any(Char::isDigit)) 24.sp else 20.sp,
            textAlign = TextAlign.Center)
    }
}

internal fun longestCompletedGap(records: List<DaymarkRecord>): Duration? =
    completedGaps(records).maxOrNull()

@Composable
private fun durationLabel(duration: Duration, historical: Boolean = false): String {
    val minutes = duration.toMinutes().coerceAtLeast(0)
    return when {
        minutes >= 1_440 -> stringResource(R.string.record_duration_days, minutes / 1_440, minutes / 60 % 24)
        minutes >= 60 -> stringResource(R.string.record_duration_hours, minutes / 60, minutes % 60)
        minutes > 0 -> stringResource(R.string.record_duration_minutes, minutes)
        else -> stringResource(if (historical) R.string.record_under_minute else R.string.record_just_now)
    }
}

@Preview(name = "首页", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "首页 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun HomePreview() {
    val now = ZonedDateTime.now()
    DaymarkTheme(dynamicColor = false) {
        HomeScreen(onRecord = {}, now = now, records = listOf(DaymarkRecord(1, now.minusHours(41).toInstant())))
    }
}
