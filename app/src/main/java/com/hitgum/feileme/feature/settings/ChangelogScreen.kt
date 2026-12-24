package com.hitgum.feileme.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme

@Composable
fun ChangelogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val groups = remember(assets) {
        assets.open("CHANGELOG.txt").bufferedReader().use { parseChangelog(it.readText()) }
    }
    val newest = groups.entries.firstOrNull()
    var expanded by rememberSaveable {
        mutableStateOf(if (newest == null) emptyList() else listOf(newest.key.name, newest.value.first().version))
    }
    fun toggle(key: String) {
        expanded = if (key in expanded) expanded - key else expanded + key
    }
    // Let rows scroll behind the gesture bar, but keep the last row clear at rest.
    FeilemeScreen(
        stringResource(R.string.changelog), modifier, onBack = onBack,
        bottomPadding = 32.dp + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    ) {
        items(groups.keys.toList(), key = { it.name }) { stage ->
            val releases = groups.getValue(stage)
            val title = when (stage) {
                ReleaseStage.Stable -> R.string.changelog_stable
                ReleaseStage.Beta -> R.string.changelog_beta
                ReleaseStage.Alpha -> R.string.changelog_alpha
            }
            Column {
                DisclosureRow(stringResource(title), stringResource(R.string.changelog_versions, releases.size),
                    stage.name in expanded, isStage = true) { toggle(stage.name) }
                AnimatedVisibility(visible = stage.name in expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        releases.forEachIndexed { index, release ->
                            val shape = when {
                                releases.size == 1 -> MaterialTheme.shapes.large
                                index == 0 -> SettingsTopShape
                                index == releases.lastIndex -> SettingsBottomShape
                                else -> MaterialTheme.shapes.extraSmall
                            }
                            Column(Modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
                                val open = release.version in expanded
                                DisclosureRow(
                                    release.version,
                                    stringResource(R.string.changelog_changes, release.changes.size),
                                    open
                                ) { toggle(release.version) }
                                AnimatedVisibility(visible = open) {
                                    ReleaseChanges(release.changes)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseChanges(changes: List<String>) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        changes.forEach { change ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("•", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                Text(change, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DisclosureRow(
    title: String, summary: String, expanded: Boolean, isStage: Boolean = false, onClick: () -> Unit
) {
    val state = stringResource(if (expanded) R.string.changelog_expanded else R.string.changelog_collapsed)
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "Disclosure arrow")
    val action = Modifier.fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { heading(); stateDescription = state }
    val arrow: @Composable () -> Unit = {
        Icon(Icons.Rounded.ArrowDropDown, null, Modifier.rotate(angle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (isStage) {
        Row(
            Modifier.clip(MaterialTheme.shapes.medium).then(action)
                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            Text(summary, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            arrow()
        }
    } else {
        ListItem(
            modifier = action,
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            headlineContent = { Text(title) },
            supportingContent = { Text(summary) },
            trailingContent = arrow
        )
    }
}

@Preview(name = "更新日志 · 大字号", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Composable
private fun ChangelogPreview() {
    FeilemeTheme(dynamicColor = false) { ChangelogScreen(onBack = {}) }
}
