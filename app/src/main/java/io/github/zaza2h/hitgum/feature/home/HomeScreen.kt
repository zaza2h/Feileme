package io.github.zaza2h.hitgum.feature.home

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    val last = records.lastOrNull()
    val elapsed = last?.let { Duration.between(it.time, now.toInstant()).coerceAtLeast(Duration.ZERO) }
    val completed = remember(records) { longestCompletedGap(records) }
    val longest = maxOf(completed ?: Duration.ZERO, elapsed ?: Duration.ZERO)
    val fill = waterFill(elapsed, fillHours)
    val view = LocalView.current
    val diameter = (LocalConfiguration.current.screenHeightDp * .36f).coerceIn(156f, 296f).dp
    DaymarkScreen(stringResource(R.string.app_name), modifier, itemSpacing = 0.dp) {
        item(key = "last-record", contentType = "overview") {
            Column(
                modifier = Modifier.fillParentMaxHeight().fillMaxWidth().padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.padding(bottom = 14.dp).sizeIn(maxWidth = diameter)
                        .fillMaxWidth().aspectRatio(1f)
                ) {
                    WaterOrb(fill, Modifier.matchParentSize())
                    if (last != null && elapsed != null && reachedWeek(elapsed)) {
                        WeekFireworks(last.id, Modifier.matchParentSize())
                    }
                }
                Text(
                    stringResource(R.string.water_percent, (fill * 100).toInt()),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                val currentText = elapsed?.let { durationLabel(it) } ?: stringResource(R.string.no_records)
                val bestText = if (last == null) "—" else durationLabel(longest, historical = true)
                val config = LocalConfiguration.current
                if (config.screenWidthDp / config.fontScale < 300) {
                    GapReading(currentText)
                    GapReading(bestText, best = true)
                } else {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        GapReading(currentText, Modifier.weight(1f))
                        GapReading(bestText, Modifier.weight(1f), best = true)
                    }
                }
                Spacer(Modifier.padding(top = 16.dp))
                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onRecord()
                    },
                    enabled = recordEnabled,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.record_now))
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
        Text(value, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

internal fun longestCompletedGap(records: List<DaymarkRecord>): Duration? =
    (1 until records.size).maxOfOrNull { Duration.between(records[it - 1].time, records[it].time) }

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
