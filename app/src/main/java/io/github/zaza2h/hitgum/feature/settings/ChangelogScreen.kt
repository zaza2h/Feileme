package io.github.zaza2h.hitgum.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.components.DaymarkScreen
import io.github.zaza2h.hitgum.ui.components.SectionHeading
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

private data class ReleaseNote(
    @param:StringRes val version: Int,
    val changes: List<Int>
)

private val ReleaseNotes = listOf(
    ReleaseNote(
        R.string.changelog_alpha_05_version,
        listOf(
            R.string.changelog_alpha_05_item_1,
            R.string.changelog_alpha_05_item_2,
            R.string.changelog_alpha_05_item_3
        )
    ),
    ReleaseNote(
        R.string.changelog_alpha_04_version,
        listOf(
            R.string.changelog_alpha_04_item_1,
            R.string.changelog_alpha_04_item_2,
            R.string.changelog_alpha_04_item_3,
            R.string.changelog_alpha_04_item_4
        )
    ),
    ReleaseNote(
        R.string.changelog_alpha_03_version,
        listOf(
            R.string.changelog_alpha_03_item_1,
            R.string.changelog_alpha_03_item_2,
            R.string.changelog_alpha_03_item_3,
            R.string.changelog_alpha_03_item_4,
            R.string.changelog_alpha_03_item_5,
            R.string.changelog_alpha_03_item_6
        )
    ),
    ReleaseNote(
        R.string.changelog_alpha_02_version,
        listOf(
            R.string.changelog_alpha_02_item_1,
            R.string.changelog_alpha_02_item_2,
            R.string.changelog_alpha_02_item_3
        )
    ),
    ReleaseNote(
        R.string.changelog_alpha_01_version,
        listOf(
            R.string.changelog_alpha_01_item_1,
            R.string.changelog_alpha_01_item_2
        )
    )
)

@Composable
fun ChangelogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    DaymarkScreen(stringResource(R.string.changelog), modifier, onBack = onBack) {
        items(items = ReleaseNotes, key = { it.version }, contentType = { "release" }) { release ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeading(stringResource(release.version))
                release.changes.forEach { change ->
                    Text(
                        text = stringResource(change),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Preview(name = "更新日志 · 大字号", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Composable
private fun ChangelogPreview() {
    DaymarkTheme(dynamicColor = false) { ChangelogScreen(onBack = {}) }
}
