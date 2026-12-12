package io.github.zaza2h.hitgum.feature.statistics

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.components.SectionHeading
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

private val TrendRanges = listOf(R.string.last_seven_days, R.string.last_thirty_days, R.string.last_twelve_months)
private val DistributionOptions = listOf(R.string.weekday_distribution, R.string.hour_distribution)

@Composable
fun StatisticsScreen(modifier: Modifier = Modifier) {
    var selectedRange by rememberSaveable { mutableIntStateOf(0) }
    var selectedDistribution by rememberSaveable { mutableIntStateOf(0) }

    DaymarkScreen(stringResource(R.string.nav_statistics), modifier) {
        item(key = "totals", contentType = "summary") {
            Column {
                SectionHeading(stringResource(R.string.all_time), Modifier.padding(bottom = 8.dp))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.total_records)) },
                    trailingContent = { Text("0", style = MaterialTheme.typography.titleMedium) }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.total_experience)) },
                    trailingContent = { Text("0", style = MaterialTheme.typography.titleMedium) }
                )
            }
        }
        item(key = "trend", contentType = "breakdown") {
            StatisticsSection(
                title = stringResource(R.string.record_trend),
                options = TrendRanges,
                selected = selectedRange,
                onSelect = { selectedRange = it },
                message = stringResource(R.string.trend_empty, stringResource(TrendRanges[selectedRange]))
            )
        }
        item(key = "distribution", contentType = "breakdown") {
            StatisticsSection(
                title = stringResource(R.string.record_distribution),
                options = DistributionOptions,
                selected = selectedDistribution,
                onSelect = { selectedDistribution = it },
                message = stringResource(
                    if (selectedDistribution == 0) R.string.weekday_empty else R.string.hour_empty
                )
            )
        }
    }
}

// FlowRow lets filters wrap at large font scales on the project's Compose BOM.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatisticsSection(
    title: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    message: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading(title)
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(index) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(stringResource(label)) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else {
                        null
                    }
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Preview(name = "统计", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "统计 · 深色大字号", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun StatisticsPreview() {
    DaymarkTheme(dynamicColor = false) { StatisticsScreen() }
}
