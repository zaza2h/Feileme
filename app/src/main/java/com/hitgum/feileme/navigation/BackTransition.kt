package com.hitgum.feileme.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.runtime.*

// Page slides reserve the remaining distance for release, even at full gesture progress.
@Composable
internal fun rememberPageSlide(
    enabled: Boolean,
    predictive: Boolean,
    onCommit: suspend (previewed: Boolean) -> Unit
): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                if (predictive) slide.snapTo(event.progress * 0.6f)
            }
            if (slide.value > 0f) slide.animateTo(1f, tween(220))
            onCommit(slide.value > 0f)
            slide.snapTo(0f)
        } catch (cancelled: CancellationException) {
            scope.launch { slide.animateTo(0f, tween(160)) }
            throw cancelled
        }
    }
    return slide
}

// Only commit after the flow completes. Cancellation returns the transition to
// the unchanged screen state, including when the user reverses mid-gesture.
@Composable
internal fun <T> rememberBackTransition(
    current: T,
    previous: T,
    predictive: Boolean,
    enabled: Boolean = true,
    onCommit: () -> Unit
): Transition<T> {
    val state = remember { SeekableTransitionState(current) }
    val transition = rememberTransition(state, label = "In-page navigation")
    var progress by remember { mutableStateOf<Float?>(null) }
    PredictiveBackHandler(enabled = enabled && current != previous) { events ->
        try {
            events.collect { event ->
                // The calendar applies its own fast-out easing after seeking.
                if (predictive) progress = event.progress * 0.45f
            }
            onCommit()
        } finally {
            progress = null
        }
    }
    LaunchedEffect(current, progress) {
        val fraction = progress
        if (fraction == null) state.animateTo(current) else state.seekTo(fraction, previous)
    }
    return transition
}
