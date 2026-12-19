package io.github.zaza2h.hitgum.feature.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.theme.LocalDisplaySettings

@Composable
private fun progressLabel(progress: RealmProgression): String =
    if (progress.goal == null) stringResource(R.string.stats_level_max)
    else stringResource(R.string.stats_level_xp, progress.earned, progress.goal)

@Composable
internal fun RealmRow(progress: RealmProgression, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val display = LocalDisplaySettings.current
    val label = stringResource(if (display.showLevel) R.string.stats_levels else R.string.stats_xp_rules)
    val xp = if (display.showExperience) progressLabel(progress) else null
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { if (xp != null) stateDescription = xp }
            .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!display.showLevel) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.stats_xp_total, progress.total), style = MaterialTheme.typography.titleSmall)
                RealmProgress(progress, Modifier.fillMaxWidth(), colors.onPrimaryContainer)
            }
        } else BoxWithConstraints(Modifier.weight(1f)) {
            val stacked = maxWidth / LocalDensity.current.fontScale < (180 + 15 * progress.rank.title.length).dp
            val level = "Lv.${progress.rank.level}"
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(progress.rank.title, style = MaterialTheme.typography.titleSmall)
                    if (stacked || !display.showExperience) Spacer(Modifier.weight(1f))
                    else RealmProgress(progress, Modifier.weight(1f), colors.onPrimaryContainer)
                    Text(level, style = MaterialTheme.typography.labelLarge)
                }
                if (stacked && display.showExperience) RealmProgress(progress, Modifier.fillMaxWidth(), colors.onPrimaryContainer)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp))
    }
}

@Composable
private fun RealmProgress(progress: RealmProgression, modifier: Modifier, tint: androidx.compose.ui.graphics.Color) {
    LinearProgressIndicator(
        progress = { progress.fraction },
        modifier = modifier.height(6.dp),
        color = tint, trackColor = tint.copy(alpha = .16f), drawStopIndicator = {}
    )
}

@Composable
internal fun RealmDialog(progress: RealmProgression, onDismiss: () -> Unit) {
    val showExperience = LocalDisplaySettings.current.showExperience
    var rules by rememberSaveable { mutableStateOf(false) }
    val current = realmGroups.indexOfFirst { progress.rank in it.ranks }
    val offset = realmGroups[current].ranks.indexOf(progress.rank)
    var expanded by rememberSaveable(current) { mutableIntStateOf(current) }
    val scroll = key(progress.rank.level) {
        rememberLazyListState(initialFirstVisibleItemIndex = if (offset > 4) current + offset - 2 else current)
    }
    if (rules && showExperience) {
        ExperienceDialog(progress) { rules = false }
        return
    }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.stats_levels))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${progress.rank.title}  Lv.${progress.rank.level}",
                        style = MaterialTheme.typography.titleMedium, color = colors.primary)
                    if (showExperience) Text(progressLabel(progress),
                        style = MaterialTheme.typography.titleSmall)
                }
                if (showExperience) {
                    RealmProgress(progress, Modifier.fillMaxWidth(), colors.primary)
                    Text(stringResource(R.string.stats_xp_total, progress.total), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            }
        },
        text = {
            LazyColumn(state = scroll, modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                realmGroups.forEachIndexed { index, group ->
                    item(key = group.name) {
                        GroupHeader(group, expanded == index) {
                            expanded = if (expanded == index) -1 else index
                            // Only one group is open, so its header index is stable after the switch.
                            if (expanded >= 0) scroll.requestScrollToItem(index)
                        }
                    }
                    if (expanded == index && group.ranks.size > 1) {
                        items(group.ranks, key = { it.level }) { rank ->
                            val selected = rank == progress.rank
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                            ) {
                                FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(rank.title, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleSmall)
                                    Text(if (selected) stringResource(R.string.stats_level_current) + "  Lv.${rank.level}"
                                        else "Lv.${rank.level}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { if (showExperience) TextButton(onClick = { rules = true }) { Text(stringResource(R.string.stats_xp_rules)) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.stats_done)) } }
    )
}

@Composable
private fun GroupHeader(group: RealmGroup, expanded: Boolean, toggle: () -> Unit) {
    val first = group.ranks.first().level
    val last = group.ranks.last().level
    val state = stringResource(if (expanded) R.string.changelog_expanded else R.string.changelog_collapsed)
    val action = if (first == last) Modifier.semantics(mergeDescendants = true) {} else
        Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = toggle).semantics { stateDescription = state }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).then(action),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(group.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        Text(if (first == last) "Lv.$first" else "Lv.$first–$last",
            style = MaterialTheme.typography.labelLarge)
        if (first != last) {
            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null)
        } else Spacer(Modifier.width(24.dp))
    }
}

@Composable
internal fun ExperienceDialog(progress: RealmProgression, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stats_xp_rules)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ValueRow(stringResource(R.string.stats_xp_record), stringResource(R.string.stats_xp_value, progress.recordXp))
                ValueRow(stringResource(R.string.stats_xp_natural), stringResource(R.string.stats_xp_value, progress.naturalXp))
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text(stringResource(R.string.stats_xp_explanation))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.stats_done)) } }
    )
}
