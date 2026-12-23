package com.hitgum.feileme.feature.settings

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.FeilemeScreen

@Composable
internal fun DataManagementScreen(onBack: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val actions = LocalTransfer.current
    FeilemeScreen(stringResource(R.string.data_management), modifier, onBack = onBack) {
        item(key = "backup") {
            SettingsGroup(stringResource(R.string.backup_group)) {
                SettingsRow(
                    title = stringResource(R.string.backup_now),
                    summary = stringResource(R.string.backup_summary),
                    icon = { Icon(painterResource(R.drawable.ic_backup_file), null) },
                    shape = SettingsTopShape, onClick = actions.backup.takeIf { enabled }
                )
                SettingsRow(
                    title = stringResource(R.string.auto_backup),
                    summary = stringResource(R.string.auto_backup_summary),
                    icon = { Icon(painterResource(R.drawable.ic_clock), null) },
                    shape = MaterialTheme.shapes.extraSmall, onClick = actions.autoBackup
                )
                SettingsRow(
                    title = stringResource(R.string.restore_title),
                    summary = stringResource(R.string.restore_summary),
                    icon = { Icon(painterResource(R.drawable.ic_import), null) },
                    shape = SettingsBottomShape, onClick = actions.restore.takeIf { enabled }
                )
            }
        }
        item(key = "transfer") {
            SettingsGroup(stringResource(R.string.transfer_group)) {
                SettingsRow(
                    title = stringResource(R.string.export_records),
                    summary = stringResource(R.string.export_summary),
                    icon = { Icon(painterResource(R.drawable.ic_export), null) },
                    shape = SettingsTopShape, onClick = actions.export.takeIf { enabled }
                )
                SettingsRow(
                    title = stringResource(R.string.import_records),
                    summary = stringResource(R.string.import_summary),
                    icon = { Icon(painterResource(R.drawable.ic_import), null) },
                    shape = MaterialTheme.shapes.extraSmall, onClick = actions.open.takeIf { enabled }
                )
                SettingsRow(
                    title = stringResource(R.string.import_zhengqi),
                    summary = stringResource(R.string.zhengqi_summary),
                    icon = { Icon(painterResource(R.drawable.ic_backup_file), null) },
                    shape = SettingsBottomShape, onClick = actions.zhengqi.takeIf { enabled }
                )
            }
        }
    }
}
