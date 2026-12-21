package com.hitgum.feileme.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun MainPages(
    selected: FeilemeTopLevelDestination,
    predictiveBack: Boolean,
    onHome: () -> Unit,
    page: @Composable (FeilemeTopLevelDestination) -> Unit
) {
    val tabs = FeilemeTopLevelDestination.entries
    // Keep off-screen tab state when NavHost saves the pager to open a detail page.
    val tabState = rememberSaveableStateHolder()
    val pager = rememberPagerState(initialPage = selected.ordinal) { tabs.size }
    val back = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    // System back always targets Home, even when several tabs lie in between.
    // Nested calendar and timeline handlers take precedence over this one.
    PredictiveBackHandler(enabled = selected != FeilemeTopLevelDestination.Home) { events ->
        try {
            events.collect { event ->
                // Reserve the last 40% of the slide for release, even if system progress saturates.
                if (predictiveBack) back.snapTo(event.progress * 0.6f)
            }
            if (back.value > 0f) {
                back.animateTo(1f, tween(220))
                pager.scrollToPage(0)
                back.snapTo(0f)
            }
            onHome()
        } catch (cancelled: CancellationException) {
            scope.launch { back.animateTo(0f, tween(160)) }
            throw cancelled
        }
    }

    LaunchedEffect(selected) {
        val target = selected.ordinal
        val start = pager.currentPage + pager.currentPageOffsetFraction
        val distance = abs(target - start)
        if (distance == 0f) return@LaunchedEffect
        // animateScrollToPage pre-jumps on a three-page trip. Scroll continuously
        // so every intervening tab appears, even when a tap reverses the motion.
        val duration = (210 + 78 * distance).roundToInt()
        pager.scroll {
            with(pager) { updateTargetPage(target) }
            animate(start, target.toFloat(), animationSpec = tween(duration, easing = FastOutSlowInEasing)) { position, _ ->
                val current = pager.currentPage + pager.currentPageOffsetFraction
                scrollBy((position - current) * pager.layoutInfo.pageSize)
            }
        }
        // Only force a final remeasure if pixel rounding left the pager off target.
        if (pager.currentPage != target || pager.currentPageOffsetFraction != 0f) {
            pager.scrollToPage(target)
        }
    }

    val showPreview by remember { derivedStateOf { back.value > 0f } }
    Box(Modifier.fillMaxSize()) {
        if (showPreview) page(FeilemeTopLevelDestination.Home)
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationX = direction * size.width * back.value
            },
            key = { tabs[it].route },
            // Keep horizontal gestures inside the calendar and charts.
            userScrollEnabled = false
        ) { index ->
            val tab = tabs[index]
            tabState.SaveableStateProvider(tab.route) { page(tab) }
        }
    }
}
