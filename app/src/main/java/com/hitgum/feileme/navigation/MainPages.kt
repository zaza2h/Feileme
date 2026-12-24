package com.hitgum.feileme.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hitgum.feileme.ui.components.LocalTabListState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun MainPages(
    selected: FeilemeTopLevelDestination,
    predictiveBack: Boolean,
    onHome: () -> Unit,
    active: Boolean = true,
    page: @Composable (FeilemeTopLevelDestination) -> Unit
) {
    val tabs = FeilemeTopLevelDestination.entries
    // Keep off-screen tab state when NavHost saves the pager to open a detail page.
    val tabState = rememberSaveableStateHolder()
    val lists = tabs.map { rememberLazyListState() }
    var previousTab by remember { mutableStateOf(selected) }
    val pager = rememberPagerState(initialPage = selected.ordinal) { tabs.size }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    // System back always targets Home, even when several tabs lie in between.
    // Nested calendar and timeline handlers take precedence over this one.
    val back = rememberPageSlide(active && selected != FeilemeTopLevelDestination.Home, predictiveBack) { previewed ->
        if (previewed) pager.scrollToPage(0)
        onHome()
    }

    LaunchedEffect(selected) {
        val target = selected.ordinal
        // Returning from a detail screen restores the same tab and its scroll position.
        if (previousTab != selected) {
            lists[target].requestScrollToItem(0)
            previousTab = selected
        }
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
            tabState.SaveableStateProvider(tab.route) {
                CompositionLocalProvider(LocalTabListState provides lists[index]) { page(tab) }
            }
        }
    }
}
