package io.github.zaza2h.hitgum.feature.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun HomeScreen(
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
    records: List<DaymarkRecord> = emptyList(),
    now: ZonedDateTime = ZonedDateTime.now(),
    recordEnabled: Boolean = true
) {
    val last = records.lastOrNull()
    val longest = remember(records) {
        records.zipWithNext { earlier, later -> Duration.between(earlier.time, later.time) }.maxOrNull()
    }
    val dateTimeFormat = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT) }
    DaymarkScreen(stringResource(R.string.app_name), modifier) {
        item(key = "last-record", contentType = "overview") {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = 224.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.since_last_record),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (last == null) {
                    Text(stringResource(R.string.no_records), style = MaterialTheme.typography.headlineMedium)
                } else {
                    Text(
                        durationLabel(Duration.between(last.time, now.toInstant()), recent = true),
                        style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        dateTimeFormat.format(last.time.atZone(now.zone)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        item(key = "longest-gap", contentType = "overview") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.longest_gap), style = MaterialTheme.typography.labelLarge)
                    Text(
                        if (longest == null) stringResource(R.string.longest_gap_empty) else durationLabel(longest),
                        style = if (longest == null) MaterialTheme.typography.bodyMedium
                            else MaterialTheme.typography.titleLarge,
                        color = if (longest == null) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        item(key = "record-action", contentType = "action") {
            Button(
                onClick = onRecord,
                enabled = recordEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.record_now))
            }
        }
    }
}

@Composable
private fun durationLabel(duration: Duration, recent: Boolean = false): String {
    val minutes = duration.toMinutes().coerceAtLeast(0)
    return when {
        minutes >= 1_440 -> stringResource(R.string.record_duration_days, minutes / 1_440, minutes / 60 % 24)
        minutes >= 60 -> stringResource(R.string.record_duration_hours, minutes / 60, minutes % 60)
        minutes > 0 -> stringResource(R.string.record_duration_minutes, minutes)
        else -> stringResource(if (recent) R.string.record_just_now else R.string.record_under_minute)
    }
}

@Preview(name = "首页", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "首页 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun HomePreview() {
    DaymarkTheme(dynamicColor = false) { HomeScreen(onRecord = {}) }
}
