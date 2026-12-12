package io.github.zaza2h.hitgum.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

@Composable
fun SettingsScreen(
    onOpenAbout: () -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showColorOptions by rememberSaveable { mutableStateOf(false) }
    val currentColor = if (dynamicColor) R.string.color_scheme_system else R.string.color_scheme_daymark

    DaymarkScreen(
        title = stringResource(R.string.settings),
        modifier = modifier,
        prominentTitle = true,
        itemSpacing = 12.dp
    ) {
        item(key = "appearance", contentType = "settings-group") {
            Column {
                SettingsGroupTitle(stringResource(R.string.appearance))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.color_scheme)) },
                    supportingContent = { Text(stringResource(currentColor)) },
                    modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                        showColorOptions = true
                    }
                )
            }
        }
        item(key = "app-information", contentType = "settings-group") {
            Column {
                SettingsGroupTitle(stringResource(R.string.app_information))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.local_only)) },
                    supportingContent = { Text(stringResource(R.string.local_only_summary)) }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.about)) },
                    supportingContent = { Text(stringResource(R.string.about_summary)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOpenAbout)
                )
            }
        }
    }

    if (showColorOptions) {
        ColorSchemeDialog(
            dynamicColor = dynamicColor,
            onDismiss = { showColorOptions = false },
            onSelect = { selected ->
                onDynamicColorChange(selected)
                showColorOptions = false
            }
        )
    }
}

@Composable
private fun SettingsGroupTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun ColorSchemeDialog(
    dynamicColor: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.color_scheme)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                ColorOption(
                    title = stringResource(R.string.color_scheme_system),
                    summary = stringResource(R.string.color_scheme_system_summary),
                    selected = dynamicColor,
                    onSelect = { onSelect(true) }
                )
                ColorOption(
                    title = stringResource(R.string.color_scheme_daymark),
                    summary = stringResource(R.string.color_scheme_daymark_summary),
                    selected = !dynamicColor,
                    onSelect = { onSelect(false) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ColorOption(title: String, summary: String, selected: Boolean, onSelect: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.heightIn(min = 48.dp).selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onSelect
        )
    )
}

@Preview(name = "设置 · 浅色", group = "常规", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(
    name = "设置 · 深色", group = "常规", widthDp = 360, heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true
)
@Preview(
    name = "设置 · 大字号 200%", group = "无障碍", widthDp = 360, heightDp = 800, fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true
)
@Composable
private fun SettingsPreview() {
    DaymarkTheme(dynamicColor = false) {
        SettingsScreen(onOpenAbout = {}, dynamicColor = false, onDynamicColorChange = {})
    }
}
