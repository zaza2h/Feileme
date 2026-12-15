package io.github.zaza2h.hitgum

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.feature.home.IndexTimeline
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class TimelineStretchTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun singleRecordStretchesAndReturnsToRest() {
        assumeTrue(ValueAnimator.areAnimatorsEnabled())
        val now = ZonedDateTime.now()
        compose.setContent {
            DaymarkTheme(dynamicColor = false) {
                Box(Modifier.size(300.dp).testTag("timeline"), propagateMinConstraints = true) {
                    IndexTimeline(listOf(DaymarkRecord(1, now.toInstant())), now.toLocalDate(), now.zone)
                }
            }
        }
        val bounds = compose.onNodeWithTag("timeline").fetchSemanticsNode().boundsInWindow
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Capture the platform stretch while the finger is still down, without waiting for idle.
        fun frame(): Bitmap = Bitmap.createBitmap(instrumentation.uiAutomation.takeScreenshot(),
            bounds.left.toInt(), bounds.top.toInt(), bounds.width.toInt(), bounds.height.toInt())
        // Wait for the activity transition to settle before taking the reference frame.
        instrumentation.waitForIdleSync()
        var before = frame()
        compose.waitUntil(3000) {
            val next = frame()
            val stable = next.sameAs(before)
            before = next
            stable
        }
        val start = SystemClock.uptimeMillis()
        fun touch(action: Int, step: Int) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                bounds.center.x, bounds.center.y + step * bounds.height / 20f, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN, 0)
        val pulled = try {
            for (step in 1..8) {
                SystemClock.sleep(16)
                touch(MotionEvent.ACTION_MOVE, step)
            }
            SystemClock.sleep(100)
            frame()
        } finally {
            touch(MotionEvent.ACTION_UP, 8)
        }
        assertFalse(before.sameAs(pulled))
        compose.waitUntil(3000) { before.sameAs(frame()) }
    }
}
