package com.hitgum.feileme.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hitgum.feileme.BuildConfig
import com.hitgum.feileme.R
import com.hitgum.feileme.ui.components.LocalHaptics
import kotlinx.coroutines.delay

private const val LaunchTaps = 7

@Composable
internal fun AboutBrand(animate: Boolean) {
    var taps by remember { mutableIntStateOf(0) }
    val launching = taps == LaunchTaps
    val haptics = LocalHaptics.current
    val colors = MaterialTheme.colorScheme
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { taps = 0 }
    }
    LaunchedEffect(animate, taps) {
        if (!animate) taps = 0
        else if (taps > 0) {
            delay(if (launching) 1800L else 900L)
            taps = 0
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.padding(vertical = 12.dp).size(88.dp).clip(RoundedCornerShape(24.dp))
                .background(colorResource(R.color.feileme_navy))
                .clickable(enabled = animate && !launching, role = Role.Button) {
                    if (taps < LaunchTaps) {
                        taps++
                        if (taps == LaunchTaps) haptics.confirm() else haptics.tick()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            RocketLogo(launching)
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface)
        Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleMedium, color = colors.primary)
        Text(
            stringResource(if (launching) R.string.rocket_launched else R.string.about_app_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = if (launching) colors.primary else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun RocketLogo(launching: Boolean) {
    val travel = remember(launching) { Animatable(0f) }
    if (launching) {
        LaunchedEffect(travel) {
            travel.animateTo(0f, keyframes {
                durationMillis = 1200
                0f at 0 using FastOutSlowInEasing
                -5f at 200
                // Wrap to the opposite corner only when the rocket is fully clipped.
                112f at 600
                -84f at 601 using LinearOutSlowInEasing
                3f at 1020 using FastOutSlowInEasing
                0f at 1200
            })
        }
        val flame = colorResource(R.color.feileme_flame)
        val coral = colorResource(R.color.feileme_coral)
        Canvas(Modifier.fillMaxSize()) {
            val distance = travel.value
            val strength = (distance / 24f).coerceIn(0f, 1f)
            if (strength == 0f) return@Canvas
            repeat(3) { index ->
                val side = (index - 1) * 5.dp.toPx()
                val start = (distance - 26f).dp.toPx()
                val end = start - (if (index == 1) 34.dp else 21.dp).toPx() * strength
                drawLine(
                    if (index == 1) flame else coral,
                    center + Offset(start + side, -start + side),
                    center + Offset(end + side, -end + side),
                    strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round, alpha = strength
                )
            }
        }
    }
    Image(
        painterResource(R.drawable.ic_flying_drop), stringResource(R.string.about_logo),
        Modifier.requiredSize(144.dp).graphicsLayer {
            translationX = travel.value.dp.toPx()
            translationY = -translationX
        }
    )
}
