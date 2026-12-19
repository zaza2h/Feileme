package io.github.zaza2h.hitgum.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.zaza2h.hitgum.BuildConfig
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier
) {
    DaymarkScreen(stringResource(R.string.about), modifier, onBack = onBack) {
        item(key = "app-information", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.app_information)) {
                SettingsRow(
                    title = stringResource(R.string.app_name),
                    summary = stringResource(R.string.about_app_summary),
                    icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    shape = SettingsTopShape
                )
                SettingsRow(
                    title = stringResource(R.string.changelog),
                    summary = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                    icon = { Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null) },
                    shape = SettingsBottomShape,
                    onClick = onOpenChangelog
                )
            }
        }
    }
}

@Preview(name = "关于 · 大字号", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Composable
private fun AboutPreview() {
    DaymarkTheme(dynamicColor = false) { AboutScreen(onBack = {}, onOpenChangelog = {}) }
}
