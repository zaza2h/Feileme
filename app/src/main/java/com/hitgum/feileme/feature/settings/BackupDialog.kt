package com.hitgum.feileme.feature.settings

import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R
import com.hitgum.feileme.data.plan
import com.hitgum.feileme.ui.components.LocalHaptics
import com.hitgum.feileme.ui.theme.FeilemeTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

@Composable
internal fun AutoBackupDialog(
    close: () -> Unit,
    choose: (Int) -> Unit,
    update: (Uri?, Int) -> Unit
) {
    val prefs = LocalContext.current.plan
    val folder = prefs.getString("tree", null)?.let(Uri::parse)
    val saved = prefs.getInt("keep", 7)
    val retention = rememberSaveable { mutableIntStateOf(saved) }
    val keep = retention.intValue
    var enabled by rememberSaveable { mutableStateOf(folder != null) }
    val pending = folder != null && (!enabled || keep != saved)
    FeilemeAlertDialog(
        onDismissRequest = close,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = stringResource(R.string.auto_backup)
                Text(title, Modifier.weight(1f))
                if (folder != null) Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = Modifier.semantics { contentDescription = title }
                )
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (folder != null && !enabled) {
                    Text("关闭后将停止每日备份，已保存的备份文件会保留。")
                } else {
                    if (folder == null) {
                        Text("选择文件夹后，系统会每天自动备份一次，具体时间由系统安排。")
                    } else {
                        BackupResult(prefs.getString("status", null))
                        val directory = folder.lastPathSegment.orEmpty()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("备份位置", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    directory.removePrefix("primary:").ifBlank { "内部存储" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(onClick = { choose(keep) }) { Text("更换") }
                        }
                    }
                    RetentionControl(retention)
                    Text("备份文件未加密，请保存在私人文件夹。", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            when {
                folder == null -> Button(onClick = { choose(keep) }) { Text("选择文件夹并开启") }
                !enabled -> Button(onClick = { update(null, saved) }) { Text("确认关闭") }
                pending -> Button(onClick = { update(folder, keep) }) { Text("保存") }
                else -> TextButton(onClick = close) { Text("完成") }
            }
        },
        dismissButton = {
            if (pending || folder == null) TextButton(onClick = close) { Text("取消") }
        }
    )
}

@Composable
private fun BackupResult(raw: String?) {
    val (message, time) = backupResultText(raw)
    val success = message == "备份成功"
    val failed = message.startsWith("备份失败")
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (failed) colors.errorContainer else colors.surfaceContainerHigh
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (success) Icons.Rounded.Check else Icons.Rounded.Info, null,
                tint = if (failed) colors.onErrorContainer else colors.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(message, style = MaterialTheme.typography.titleSmall)
                if (time != null) Text(time, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun RetentionControl(retention: MutableIntState) {
    val keep = retention.intValue
    val haptics = LocalHaptics.current
    fun step(delta: Int) {
        val next = retention.intValue + delta
        if (next !in 1..30) return
        retention.intValue = next
        haptics.tick()
    }
    val stack = LocalDensity.current.fontScale > 1.2f
    if (stack) Text("保留份数", style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!stack) Text("保留份数", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        RetentionButton("−", "减少保留份数", keep > 1) { step(-1) }
        Row(
            Modifier.padding(horizontal = 8.dp).clearAndSetSemantics { contentDescription = "$keep 份" },
            verticalAlignment = Alignment.CenterVertically
        ) {
            val style = MaterialTheme.typography.titleMedium
            val width = with(LocalDensity.current) { (style.fontSize * 1.4f).toDp() }
            AnimatedContent(
                targetState = keep,
                modifier = Modifier.width(width).clipToBounds(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    slideInVertically(tween(160)) { direction * it } togetherWith
                        slideOutVertically(tween(160)) { -direction * it }
                },
                label = "Retention count"
            ) { Text(it.toString(), style = style, maxLines = 1) }
            Text(" 份", style = style)
        }
        RetentionButton("+", "增加保留份数", keep < 30) { step(1) }
    }
}

@Composable
private fun RetentionButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> scale.animateTo(0.88f, tween(80))
                is PressInteraction.Release -> {
                    // Even a quick tap can release before the first animation frame.
                    if (scale.value > 0.94f) scale.animateTo(0.94f, tween(35))
                    scale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 700f))
                }
                is PressInteraction.Cancel -> scale.animateTo(1f, tween(90))
            }
        }
    }
    FilledTonalIconButton(
        onClick = onClick, enabled = enabled, interactionSource = source,
        modifier = Modifier.semantics { contentDescription = label }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    ) { Text(symbol, style = MaterialTheme.typography.titleLarge) }
}

@Preview(widthDp = 360, heightDp = 720, fontScale = 1.3f)
@Composable
private fun BackupDialogPreview() {
    FeilemeTheme(dynamicColor = false) { AutoBackupDialog({}, {}, { _, _ -> }) }
}
