package com.hitgum.feileme.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

@Composable
internal fun FeilemeActionButton(
    label: String,
    icon: @Composable () -> Unit,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
    tonal: Boolean = false,
    showContent: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    val pressScale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press ->
                    pressScale.animateTo(.96f, tween(80, easing = LinearOutSlowInEasing))
                is PressInteraction.Release -> {
                    // Even a same-frame tap gets a short, continuous dip before returning.
                    if (pressScale.value > .98f) {
                        pressScale.animateTo(.98f, tween(32, easing = LinearOutSlowInEasing))
                    }
                    pressScale.animateTo(1f, tween(150))
                }
                is PressInteraction.Cancel -> pressScale.animateTo(1f, tween(100))
            }
        }
    }
    val colors = if (tonal) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors()
    Button(
        onClick = onClick,
        enabled = enabled && !saving,
        colors = if (enabled && saving) colors.copy(
            disabledContainerColor = colors.containerColor,
            disabledContentColor = colors.contentColor
        ) else colors,
        interactionSource = source,
        modifier = modifier.heightIn(min = 56.dp).drawWithContent {
            scale(pressScale.value) { this@drawWithContent.drawContent() }
        }
    ) {
        if (showContent) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(label)
        }
    }
}
