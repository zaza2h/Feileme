package com.hitgum.feileme

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import com.hitgum.feileme.feature.home.HomeScreen
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.IndexBand
import com.hitgum.feileme.feature.home.IndexTimeline
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class TimelineStretchTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun predictiveDragKeepsNodesUntilCommitAndCancellationOnlyRestoresOrb() {
        val now = ZonedDateTime.now()
        val records = List(5) { FeilemeRecord(it + 1L, now.minusDays(it * 7L).toInstant()) }
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                HomeScreen(onRecord = {}, records = records, now = now)
            }
        }
        val activity = compose.activity
        val dispatcher = activity.onBackPressedDispatcher
        val open = compose.onNodeWithContentDescription(activity.getString(R.string.expand_timeline))
        val orb = compose.onNodeWithContentDescription(activity.getString(R.string.collapse_timeline))
        val row = compose.onNodeWithText(activity.getString(R.string.record_index_band, 28, 34), useUnmergedTree = true)
        fun event(p: Float) = BackEventCompat(p * 300f, 200f, p, BackEventCompat.EDGE_LEFT)
        fun width() = orb.fetchSemanticsNode().boundsInRoot.width
        fun start() = compose.runOnIdle { dispatcher.dispatchOnBackStarted(event(0f)) }
        fun drag(p: Float) = compose.runOnIdle { dispatcher.dispatchOnBackProgressed(event(p)) }
        open.performClick()
        val initial = width()
        val left = row.fetchSemanticsNode().boundsInRoot.left
        start()
        drag(.25f)
        val quarter = width()
        check(quarter > initial)
        drag(1f)
        check(width() > quarter)
        val clock = compose.mainClock
        clock.autoAdvance = false
        try {
            compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
            repeat(12) {
                clock.advanceTimeByFrame()
                check(kotlin.math.abs(row.fetchSemanticsNode().boundsInRoot.left - left) <= 1f)
                row.assertIsDisplayed()
            }
            check(width() == initial)
            start()
            drag(.5f)
            clock.advanceTimeBy(48)
            compose.runOnUiThread { dispatcher.onBackPressed() }
            clock.advanceTimeBy(320)
            open.assertIsDisplayed()
            row.assertDoesNotExist()
        } finally {
            clock.autoAdvance = true
        }
    }

    @Test fun nodeContentAppearsInOrderAndReverses() {
        val reveal = mutableFloatStateOf(0f)
        val bands = List(3) { IndexBand(it * 7, 1, 30) }
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                Box(Modifier.size(320.dp).testTag("timeline"), propagateMinConstraints = true) {
                    IndexTimeline(bands, reveal.floatValue)
                }
            }
        }
        val timeline = compose.onNodeWithTag("timeline")
        fun frame(progress: Float): List<Bitmap> {
            compose.runOnIdle { reveal.floatValue = progress }
            val image = timeline.captureToImage().asAndroidBitmap()
            val origin = timeline.fetchSemanticsNode().boundsInRoot.topLeft
            return bands.map { band ->
                val label = compose.activity.getString(R.string.record_index_band, band.youngestDays, band.oldestDays)
                val bounds = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                Bitmap.createBitmap(image, (bounds.left - origin.x).toInt(), (bounds.top - origin.y).toInt(),
                    bounds.width.toInt(), bounds.height.toInt())
            }
        }
        val hidden = frame(0f)
        val opening = frame(285f)
        check(!opening.first().sameAs(hidden.first()) && opening.last().sameAs(hidden.last()))
        val shown = frame(800f)
        check(shown.indices.all { !shown[it].sameAs(hidden[it]) })
        val closing = frame(285f)
        check(opening.indices.all { opening[it].sameAs(closing[it]) })
        val reset = frame(0f)
        check(hidden.indices.all { hidden[it].sameAs(reset[it]) })
    }

    @Test
    fun singleRecordStretchesAndReturnsToRest() {
        assumeTrue(ValueAnimator.areAnimatorsEnabled())
        val now = ZonedDateTime.now()
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                Box(Modifier.size(300.dp).testTag("timeline"), propagateMinConstraints = true) {
                    IndexTimeline(listOf(FeilemeRecord(1, now.toInstant())), now.toLocalDate(), now.zone)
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
