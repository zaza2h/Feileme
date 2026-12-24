package com.hitgum.feileme.feature.home

import android.content.res.Configuration
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

private const val OrbMillis = 500

@Composable
internal fun HomeScreen(
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
    records: List<FeilemeRecord> = emptyList(),
    now: ZonedDateTime = ZonedDateTime.now(),
    fillHours: Int = DefaultFillHours,
    predictiveBack: Boolean = true,
    recordEnabled: Boolean = true,
    saving: Boolean = false,
    cachedHistory: Lazy<GapHistory>? = null,
    selected: Boolean = true
) {
    val history = cachedHistory?.value ?: remember(records, now.zone) { gapHistory(records, now.zone) }
    val today = now.toLocalDate()
    val timelineBands = remember(records, today, now.zone) { lazy { timelineBands(records, today, now.zone) } }
    val last = history.last
    val current = history.currentAt(now)
    val longest = history.longestAt(now)
    val fill = waterFill(current?.duration, fillHours)
    val diameter = (LocalConfiguration.current.screenHeightDp * .36f).coerceIn(156f, 296f).dp
    var expanded by remember { mutableStateOf(false) }
    // A short trip to a neighbouring tab may leave this page composed.
    LaunchedEffect(selected) { if (!selected) expanded = false }
    val elapsed = remember { Animatable(0f) }
    val preview = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var backExit by remember { mutableStateOf(false) }
    // Preview only the orb and layout. Node exit starts on commit, never on cancellation.
    PredictiveBackHandler(enabled = selected && expanded) { events ->
        try {
            events.collect { event ->
                if (predictiveBack) preview.snapTo(event.progress.coerceIn(0f, 1f))
            }
            backExit = true
            expanded = false
        } catch (cancelled: CancellationException) {
            scope.launch { preview.animateTo(0f, tween(120)) }
            throw cancelled
        }
    }
    LaunchedEffect(expanded && selected) {
        val open = expanded && selected
        if (open) {
            backExit = false
            if (preview.value > 0f) launch { preview.animateTo(0f, tween(120)) }
        }
        val duration = when {
            open -> TimelineOpenMillis
            backExit -> 240
            else -> 500
        }
        val target = if (open) TimelineOpenMillis.toFloat() else 0f
        val distance = kotlin.math.abs(target - elapsed.value) / TimelineOpenMillis
        elapsed.animateTo(target, tween((duration * distance).toInt(), easing = LinearEasing))
        if (!open) preview.snapTo(0f)
    }
    val action = stringResource(if (expanded) R.string.collapse_timeline else R.string.expand_timeline)
    FeilemeScreen(
        stringResource(R.string.app_name), modifier,
        itemSpacing = 0.dp, bottomPadding = 0.dp
    ) {
        item(key = "last-record", contentType = "overview") {
            // Composition and measurement must agree on which children exist, even on reversal.
            val millis = elapsed.value
            val progress = FastOutSlowInEasing.transform((millis / OrbMillis).coerceIn(0f, 1f)) *
                (1f - .24f * preview.value)
            val showTimeline = millis > TimelineStartMillis
            Layout(modifier = Modifier.fillMaxWidth(), content = {
                // Measure the viewport separately. Applying fillParentMaxHeight to the
                // layout itself also caps its height, hiding the button on short screens.
                Spacer(Modifier.fillParentMaxHeight())
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(lerp(20.dp, 4.dp, progress))
                ) {
                    Box(
                        Modifier.sizeIn(maxWidth = lerp(diameter, 96.dp, progress))
                            .fillMaxWidth().aspectRatio(1f)
                            .clip(CircleShape)
                            .semantics { contentDescription = action }
                            .clickable(enabled = selected, role = Role.Button) { expanded = !expanded }
                    ) {
                        WaterOrb(fill, Modifier.matchParentSize(), flat = progress, selected = selected)
                        if (selected && !expanded && last != null && current?.estimated == false && reachedWeek(current.duration)) {
                            WeekFireworks(last.id, Modifier.matchParentSize())
                        }
                    }
                    Text(
                        stringResource(
                            if (current?.estimated == true) R.string.water_percent_estimated else R.string.water_percent,
                            (fill * 100).toInt()
                        ),
                        style = lerp(MaterialTheme.typography.displayLarge, MaterialTheme.typography.titleLarge, progress),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (progress < 1f) {
                    HomeOverview(current, longest, recordEnabled && selected && !expanded && progress == 0f, saving, onRecord)
                }
                if (showTimeline) IndexTimeline(timelineBands.value, millis)
            }) { children, constraints ->
                // Animate the inset inside this item without rebuilding the outer list or app bar.
                val bottom = lerp(32.dp, 0.dp, progress).roundToPx()
                val viewport = (children[0].measure(constraints).height - bottom).coerceAtLeast(0)
                val loose = constraints.copy(minHeight = 0)
                val header = children[1].measure(loose)
                val overview = if (progress < 1f) children[2].measure(loose) else null
                val inset = 12.dp.roundToPx()
                val natural = header.height + (overview?.height ?: 0) + 2 * inset
                val top = inset + lerp(((viewport - natural) / 2).coerceAtLeast(0), 0, progress)
                val start = top + header.height + inset
                val height = maxOf(viewport, lerp(natural, viewport, progress))
                val list = if (showTimeline) {
                    children.last().measure(Constraints.fixed(constraints.maxWidth,
                        (height - start).coerceAtLeast(80.dp.roundToPx())))
                } else null
                layout(constraints.maxWidth, maxOf(height, start + (list?.height ?: 0)) + bottom) {
                    header.placeRelative((constraints.maxWidth - header.width) / 2, top)
                    if (!showTimeline) {
                        overview?.placeRelativeWithLayer(0, top + header.height) {
                            alpha = 1f - millis / TimelineStartMillis
                            translationY = progress * 64.dp.toPx()
                        }
                    }
                    list?.placeRelative(0, start)
                }
            }
        }
    }
}

@Composable
private fun HomeOverview(current: HomeGap?, longest: HomeGap?, enabled: Boolean, saving: Boolean, onRecord: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val currentText = current?.let { gapLabel(it) } ?: stringResource(R.string.no_records)
        val bestText = longest?.let { gapLabel(it, historical = true) } ?: "—"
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
        RecordNowButton(enabled, saving, onRecord)
    }
}

@Composable
internal fun RecordNowButton(enabled: Boolean, saving: Boolean, onRecord: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressScale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press ->
                    pressScale.animateTo(.96f, tween(80, easing = LinearOutSlowInEasing))
                is PressInteraction.Release -> {
                    // Even a same-frame tap gets a short, continuous dip before returning.
                    if (pressScale.value > .98f) {
                        pressScale.animateTo(.98f, tween(32, easing = LinearOutSlowInEasing))
                    }
                    pressScale.animateTo(1f, tween(150))
                }
                is PressInteraction.Cancel -> pressScale.animateTo(1f, tween(100))
            }
        }
    }
    val colors = ButtonDefaults.buttonColors()
    Button(
        onClick = onRecord,
        enabled = enabled && !saving,
        colors = if (enabled && saving) colors.copy(
            disabledContainerColor = colors.containerColor,
            disabledContentColor = colors.contentColor
        ) else colors,
        interactionSource = source,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).drawWithContent {
            scale(pressScale.value) { this@drawWithContent.drawContent() }
        }
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.record_now))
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

@Composable
private fun gapLabel(gap: HomeGap, historical: Boolean = false): String {
    if (gap.estimated) {
        return if (gap.duration.isZero) stringResource(R.string.gap_same_day)
        else stringResource(R.string.gap_approx_days, gap.duration.toDays())
    }
    val minutes = gap.duration.toMinutes().coerceAtLeast(0)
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
    FeilemeTheme(dynamicColor = false) {
        HomeScreen(onRecord = {}, now = now, records = listOf(FeilemeRecord(1, now.minusHours(41).toInstant())))
    }
}
