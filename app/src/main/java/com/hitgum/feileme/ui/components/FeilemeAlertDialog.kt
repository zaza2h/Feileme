package com.hitgum.feileme.ui.components

import android.view.WindowManager.LayoutParams
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import java.util.function.Consumer

@Composable
internal fun FeilemeAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = {
            DialogBackdrop()
            text()
        }
    )
}

@Composable
private fun DialogBackdrop() {
    // Inside the dialog composition, this is the dialog window, never the activity.
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val colors = MaterialTheme.colorScheme
    val dim = if (colors.surface.luminance() < colors.onSurface.luminance()) .38f else .28f
    val radius = with(LocalDensity.current) { 20.dp.roundToPx() }
    val originalDim = remember(window) { window.attributes.dimAmount }
    DisposableEffect(window, radius, dim) {
        val manager = window.windowManager
        val listener = Consumer<Boolean> { enabled ->
            window.attributes = window.attributes.apply {
                setBackdrop(enabled, radius, dim, originalDim)
            }
        }
        // Android delivers the initial state and subsequent power/device policy changes.
        manager.addCrossWindowBlurEnabledListener(listener)
        onDispose {
            // Leave the dim layer to the system for the window's dismissal animation.
            manager.removeCrossWindowBlurEnabledListener(listener)
        }
    }
}

internal fun LayoutParams.setBackdrop(enabled: Boolean, radius: Int, dim: Float, originalDim: Float) {
    flags = if (enabled) flags or LayoutParams.FLAG_BLUR_BEHIND
            else flags and LayoutParams.FLAG_BLUR_BEHIND.inv()
    blurBehindRadius = if (enabled) radius else 0
    dimAmount = if (enabled) dim else originalDim
}
