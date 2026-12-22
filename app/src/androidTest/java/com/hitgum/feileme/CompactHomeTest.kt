package com.hitgum.feileme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.feature.home.HomeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CompactHomeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun largeTextCanScrollFromWholeOrbToWholeRecordButton() {
        var taps = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FeilemeTheme(dynamicColor = false) {
                    Box(Modifier.size(320.dp, 400.dp)) {
                        HomeScreen(onRecord = { taps++ })
                    }
                }
            }
        }
        val orb = compose.onNodeWithContentDescription("展开打胶时间轴")
        val bounds = orb.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(bounds.width, bounds.height, 1f)
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        val record = compose.onNodeWithText("记录现在")
        record.assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        record.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, taps) }
    }
}
