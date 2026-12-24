package com.hitgum.feileme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.feature.home.RecordNowButton
import com.hitgum.feileme.ui.theme.FeilemeTheme
import org.junit.Rule
import org.junit.Test

class RecordNowButtonTest {
    @get:Rule val compose = createComposeRule()
    private val enabled = mutableStateOf(true)
    private val saving = mutableStateOf(false)
    private var clicks = 0

    private fun showButton(): SemanticsNodeInteraction {
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                Box(Modifier.width(288.dp).background(Color.Magenta)) {
                    RecordNowButton(enabled.value, saving.value) { clicks++ }
                }
            }
        }
        return compose.onNode(hasClickAction()).assertHeightIsAtLeast(56.dp)
    }

    private fun SemanticsNodeInteraction.edge() =
        captureToImage().toPixelMap().let { it[2, it.height / 2] }

    @Test fun pressScalesDrawingOnlyAndCancelRestoresIt() {
        val button = showButton()
        val bounds = button.fetchSemanticsNode().boundsInRoot
        check(button.edge() != Color.Magenta)
        button.performTouchInput { down(center) }
        check(button.edge() == Color.Magenta)
        check(button.fetchSemanticsNode().boundsInRoot == bounds)
        button.performTouchInput {
            moveTo(Offset(center.x, -height.toFloat()))
            up()
        }
        check(button.edge() != Color.Magenta && clicks == 0)
        compose.runOnIdle { enabled.value = false }
        button.assertIsNotEnabled().performTouchInput { down(center) }
        check(button.edge() != Color.Magenta)
        button.performTouchInput { up() }
        compose.runOnIdle { check(clicks == 0) }
    }

    @Test fun savingBlocksRepeatedTapsWithoutChangingColors() {
        val button = showButton()
        val idle = button.captureToImage()
        repeat(3) {
            compose.runOnIdle { saving.value = true }
            button.assertIsNotEnabled()
            check(button.captureToImage().asAndroidBitmap().sameAs(idle.asAndroidBitmap()))
            button.performTouchInput { repeat(3) { click() } }
            compose.runOnIdle {
                check(clicks == 0)
                saving.value = false
            }
            button.assertIsEnabled()
        }
        compose.runOnIdle { enabled.value = false }
        check(!button.captureToImage().asAndroidBitmap().sameAs(idle.asAndroidBitmap()))
        compose.runOnIdle { enabled.value = true }
        button.performTouchInput { click() }
        compose.runOnIdle { check(clicks == 1) }
    }

    @Test fun quickTapReturnsToFullSizeAndClicksOnce() {
        val button = showButton()
        fun inset(): Int {
            val pixels = button.captureToImage().toPixelMap()
            return (0 until pixels.width).first { pixels[it, pixels.height / 2] != Color.Magenta }
        }
        val resting = inset()
        compose.mainClock.autoAdvance = false
        try {
            button.performTouchInput { down(center); advanceEventTime(32); up() }
            compose.mainClock.advanceTimeBy(64)
            val released = inset()
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) check(released > resting)
            check(clicks == 1)
            compose.mainClock.advanceTimeBy(64)
            check(inset() <= released)
            compose.mainClock.advanceTimeBy(160)
            check(inset() == resting && clicks == 1)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
