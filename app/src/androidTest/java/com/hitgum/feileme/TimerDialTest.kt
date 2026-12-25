package com.hitgum.feileme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.data.Stopwatch
import com.hitgum.feileme.feature.timer.TimerDial
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class TimerDialTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wideDigitsFitNarrowDial() = checkDial(240, FontFamily.Monospace)
    @Test fun defaultDigitsFitFullDial() = checkDial(332, FontFamily.Default)

    private fun checkDial(width: Int, font: FontFamily) {
        val elapsed = mutableLongStateOf(235390)
        val base = Typography()
        compose.setContent {
            MaterialTheme(typography = Typography(
                displayLarge = base.displayLarge.copy(fontFamily = font),
                titleLarge = base.titleLarge.copy(fontFamily = font)
            )) {
                Box(Modifier.width(width.dp).testTag("dial")) {
                    TimerDial(Stopwatch(0, elapsed.longValue, null))
                }
            }
        }
        val cases = listOf(235390L to "03:55.39", 3600880L to "1:00:00.88", 36000880L to "10:00:00.88") +
            (0..9).map { (1380050L + it * 1000L) to "23:0$it.05" }
        val dial = compose.onNodeWithTag("dial").fetchSemanticsNode().boundsInRoot
        for ((ms, reading) in cases) {
            compose.runOnIdle { elapsed.longValue = ms }
            val whole = reading.substringBefore('.')
            val decimal = reading.takeLast(3)
            val left = compose.onNodeWithText(whole, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val right = compose.onNodeWithText(decimal, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals(dial.center.x, (left.left + right.right) / 2, 1f)
            assertTrue(right.right - left.left <= dial.width * .69f + 1)
            assertEquals(left.right, right.left, 1f)
            for (part in listOf(whole, decimal)) {
                val results = mutableListOf<TextLayoutResult>()
                compose.onNodeWithText(part, useUnmergedTree = true)
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
                        it(results)
                    }
                val result = results.single()
                // With softWrap off, the paragraph reports infinite width. Check the rendered line.
                assertFalse("$part clipped vertically", result.didOverflowHeight)
                assertTrue("$part clipped horizontally", result.getLineRight(0) <= result.size.width)
                assertEquals(part.length, result.getLineEnd(0))
                for (index in part.indices) {
                    val bounds = result.getBoundingBox(index)
                    assertTrue("$part at $index: $bounds outside ${result.size}",
                        bounds.left >= 0 && bounds.right <= result.size.width)
                }
            }
        }
    }
}
