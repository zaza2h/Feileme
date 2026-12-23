package com.hitgum.feileme.feature.settings

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme

private const val PROJECT_URL = "https://github.com/zaza2h/Feileme"

private enum class AboutDialog { Privacy, Licenses, Project }

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dialog by rememberSaveable { mutableStateOf<AboutDialog?>(null) }
    val handler = LocalUriHandler.current
    val context = LocalContext.current
    fun open(url: String) {
        try {
            handler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }
    FeilemeScreen(stringResource(R.string.about), modifier, onBack = onBack) {
        item(key = "brand") { AboutBrand(animate = dialog == null) }
        item(key = "app-information", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.app_information)) {
                SettingsRow(
                    title = stringResource(R.string.changelog),
                    icon = { Icon(Icons.AutoMirrored.Rounded.List, null) },
                    shape = SettingsTopShape,
                    onClick = onOpenChangelog
                )
                SettingsRow(
                    title = stringResource(R.string.project_home),
                    icon = { Icon(painterResource(R.drawable.ic_open_external), null) },
                    shape = MaterialTheme.shapes.extraSmall,
                    onClick = { open(PROJECT_URL) }
                )
                SettingsRow(
                    title = "下载最新版本",
                    icon = { Icon(painterResource(R.drawable.ic_open_external), null) },
                    shape = SettingsBottomShape,
                    onClick = { open("$PROJECT_URL/releases") }
                )
            }
        }
        item(key = "privacy", contentType = "settings-group") {
            SettingsGroup(stringResource(R.string.privacy_open_source)) {
                SettingsRow(
                    title = stringResource(R.string.privacy_notice),
                    icon = { Icon(Icons.Rounded.Lock, null) },
                    shape = SettingsTopShape,
                    onClick = { dialog = AboutDialog.Privacy }
                )
                SettingsRow(
                    title = stringResource(R.string.library_licenses),
                    icon = { Icon(Icons.Rounded.Info, null) },
                    shape = SettingsBottomShape,
                    onClick = { dialog = AboutDialog.Licenses }
                )
            }
        }
    }
    dialog?.let { current ->
        if (current == AboutDialog.Project) {
            ProjectLicenseDialog { dialog = AboutDialog.Licenses }
            return@let
        }
        val close = { dialog = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(if (current == AboutDialog.Privacy)
                R.string.privacy_notice else R.string.library_licenses)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (current) {
                        AboutDialog.Privacy -> {
                            val details = stringArrayResource(R.array.privacy_details)
                            stringArrayResource(R.array.privacy_topics).forEachIndexed { index, topic ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(topic, Modifier.semantics { heading() },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary)
                                    Text(details[index])
                                }
                            }
                        }
                        AboutDialog.Licenses -> LicenseList(::open) { dialog = AboutDialog.Project }
                        AboutDialog.Project -> Unit
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("关闭") } }
        )
    }
}

@Composable
private fun ProjectLicenseDialog(back: () -> Unit) {
    var full by rememberSaveable { mutableStateOf(false) }
    if (full) {
        FullLicenseDialog { full = false }
        return
    }
    AlertDialog(
        onDismissRequest = back,
        title = { Text(stringResource(R.string.project_license)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("GPL-3.0-only", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.project_license_summary))
                HorizontalDivider()
                Text(stringResource(R.string.brand_notice), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.brand_notice_summary))
                Text("Copyright © 2026 zaza2h", style = MaterialTheme.typography.bodySmall)
            }
        },
        dismissButton = { TextButton(onClick = back) { Text(stringResource(R.string.back)) } },
        confirmButton = {
            TextButton(onClick = { full = true }) { Text(stringResource(R.string.read_full_license)) }
        }
    )
}

@Composable
private fun FullLicenseDialog(back: () -> Unit) {
    val assets = LocalContext.current.assets
    val paragraphs = remember(assets) {
        assets.open("LICENSE").bufferedReader().use { it.readText() }
            .trim().split(Regex("""\r?\n\s*\r?\n"""))
            .map { it.trim() }
    }
    val notice = remember(assets) {
        assets.open("NOTICE.txt").bufferedReader().use { it.readText() }
    }
    AlertDialog(
        onDismissRequest = back,
        title = { Text("GNU GPL 3.0") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(paragraphs) { Text(it) }
                item { HorizontalDivider() }
                item { Text(notice) }
            }
        },
        confirmButton = { TextButton(onClick = back) { Text(stringResource(R.string.back)) } }
    )
}

@Composable
private fun LicenseList(open: (String) -> Unit, showProject: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("本项目", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        LicenseCard("GPL-3.0-only", "飞了么源代码许可与品牌声明",
            external = false, onClick = showProject)
        Text("第三方组件", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        LicenseCard("Apache License 2.0", "AndroidX、Jetpack Compose\nKotlin、Kotlin 协程") {
            open("https://www.apache.org/licenses/LICENSE-2.0")
        }
        LicenseCard("MIT License", "MaterialKolor") {
            open("https://github.com/jordond/materialkolor/blob/master/LICENSE")
        }
    }
}

@Composable
private fun LicenseCard(name: String, libraries: String, external: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLowest)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface)
                if (external) {
                    Icon(painterResource(R.drawable.ic_open_external), stringResource(R.string.open_license),
                        Modifier.size(20.dp), tint = colors.primary)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.primary)
                }
            }
            Text(libraries, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Preview(name = "开源许可", widthDp = 320, showBackground = true)
@Preview(name = "开源许可 大字号", widthDp = 320, fontScale = 1.6f, showBackground = true)
@Composable
private fun LicenseListPreview() {
    FeilemeTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Box(Modifier.padding(24.dp)) { LicenseList({}, {}) }
        }
    }
}

@Preview(name = "关于 大字号", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Composable
private fun AboutPreview() {
    FeilemeTheme(dynamicColor = false) { AboutScreen(onBack = {}, onOpenChangelog = {}) }
}
