package io.github.zaza2h.hitgum.feature.lock

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme

internal data class LockControls(val options: LockOptions, val change: (LockOptions) -> Unit)

internal val LocalLockControls = compositionLocalOf { LockControls(LockOptions()) {} }

@Composable
internal fun LockGate(lock: AppLock, content: @Composable () -> Unit) {
    val state = rememberSaveableStateHolder()
    if (lock.locked) {
        LockedScreen(lock.message, lock::unlock)
    } else {
        CompositionLocalProvider(LocalLockControls provides LockControls(lock.options, lock::change)) {
            state.SaveableStateProvider("unlocked", content)
        }
    }
}

@Composable
internal fun LockedScreen(message: String?, onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Rounded.Lock, null, Modifier.padding(24.dp).size(36.dp))
            }
            Text(
                stringResource(R.string.locked_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center
            )
            Text(
                message ?: stringResource(R.string.locked_summary),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
            )
            Button(onClick = onUnlock, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.unlock))
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 740, fontScale = 1.5f)
@Composable
private fun LockedPreview() {
    DaymarkTheme(dynamicColor = false) { LockedScreen(null) {} }
}
