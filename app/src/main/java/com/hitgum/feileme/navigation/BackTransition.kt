package com.hitgum.feileme.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.runtime.*

// NavHost seeks the pop tween directly. Keep early movement small while
// still reaching the destination at the end of a completed pop.
internal val BackSlideEasing = Easing { p -> p * (0.35f + 0.65f * p) }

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
                // Timeline and calendar apply their own fast-out easing after seeking.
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
