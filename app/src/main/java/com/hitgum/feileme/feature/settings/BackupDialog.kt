package com.hitgum.feileme.feature.settings

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import com.hitgum.feileme.data.plan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@Composable
internal fun BackupDialog(close: () -> Unit, save: () -> Unit, restore: () -> Unit,
    choose: (Int) -> Unit, update: (Uri?, Int) -> Unit
) {
    val prefs = LocalContext.current.plan
    val folder = prefs.getString("tree", null)?.let(Uri::parse)
    val saved = prefs.getInt("keep", 7)
    var keep by rememberSaveable { mutableIntStateOf(saved) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("备份与恢复") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("备份包含记录（最多 5 万条）和常用偏好，不含应用锁和备份计划。文件未加密，请保存在私人目录。")
                TextButton(onClick = { close(); save() }) { Text("创建备份") }
                TextButton(onClick = { close(); restore() }) { Text("从文件恢复") }
                HorizontalDivider()
                Text("每日备份", style = MaterialTheme.typography.titleMedium)
                Text(if (folder == null) "未开启。选择目录后由系统每天安排一次，执行时间可能延后。"
                    else "已开启 · ${folder.lastPathSegment}\n${prefs.getString("status", "等待首次备份")}")
                Text("保留最近 $keep 份自动备份")
                Row {
                    TextButton(enabled = keep > 1, onClick = { keep-- }) { Text("减少") }
                    TextButton(enabled = keep < 30, onClick = { keep++ }) { Text("增加") }
                }
                TextButton(onClick = { choose(keep) }) {
                    Text(if (folder == null) "选择目录并开启" else "更换目录")
                }
                if (folder != null) {
                    if (keep != saved) TextButton(onClick = { update(folder, keep) }) { Text("保存保留份数") }
                    TextButton(onClick = { update(null, saved) }) { Text("关闭每日备份") }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("关闭") } }
    )
}
