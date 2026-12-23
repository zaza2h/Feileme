package com.hitgum.feileme

import androidx.activity.BackEventCompat
import androidx.annotation.StringRes
import androidx.test.espresso.Espresso.pressBack
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertIsSelected
import com.hitgum.feileme.feature.settings.ReleaseStage
import com.hitgum.feileme.feature.settings.parseChangelog
import org.junit.Rule
import org.junit.Test

class FeilemeNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsSurviveRecreationAndBackground() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        compose.waitForIdle()
        val scenario = compose.activityRule.scenario
        scenario.recreate()
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.onNodeWithText(label(R.string.color_scheme)).assertIsDisplayed()
    }

    @Test
    fun predictiveSlideLeavesRoomForReleaseAndReversesOnCancel() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        val row = compose.onNodeWithText(label(R.string.color_scheme))
        val start = row.fetchSemanticsNode().boundsInRoot.left
        val width = compose.activity.window.decorView.width
        val dispatcher = compose.activity.onBackPressedDispatcher
        fun event(p: Float) = BackEventCompat(width * p, 100f, p, BackEventCompat.EDGE_LEFT)
        compose.runOnIdle { dispatcher.dispatchOnBackStarted(event(0f)) }
        fun drag(p: Float): Float {
            compose.runOnIdle { dispatcher.dispatchOnBackProgressed(event(p)) }
            return (row.fetchSemanticsNode().boundsInRoot.left - start) / width
        }
        val halfway = drag(0.5f)
        org.junit.Assert.assertEquals(0.30f, halfway, 0.02f)
        org.junit.Assert.assertEquals(0.60f, drag(1f), 0.02f)
        org.junit.Assert.assertEquals(halfway, drag(0.5f), 0.02f)
        compose.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        org.junit.Assert.assertEquals(start, row.fetchSemanticsNode().boundsInRoot.left, 1f)
    }

    @Test
    fun homeTimelineHidesRecordAndClosesOnTapOrBack() {
        val open = compose.onNodeWithContentDescription(label(R.string.expand_timeline))
        val timeline = compose.onNodeWithText(label(R.string.record_index_timeline))
        val record = compose.onNodeWithText(label(R.string.record_now))
        open.performClick()
        timeline.assertIsDisplayed()
        record.assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.collapse_timeline)).performClick()
        record.assertIsDisplayed()
        open.performClick()
        timeline.assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        timeline.assertDoesNotExist()
        record.assertIsDisplayed()
        open.performClick()
        compose.onNodeWithText(label(R.string.nav_statistics)).performClick()
        timeline.assertDoesNotExist()
        compose.onNodeWithText(label(R.string.nav_home)).performClick()
        record.assertIsDisplayed()
    }

    @Test
    fun recordActionUpdatesTheIndexAndCanBeUndone() {
        compose.onNodeWithText(label(R.string.record_now)).performClick()
        val saved = label(R.string.record_saved)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(saved)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(label(R.string.record_just_now)).assertIsDisplayed()

        compose.onNodeWithText(label(R.string.nav_statistics)).performClick()
        val value = compose.activity.getString(R.string.record_index_value, 3.0)
        compose.onNodeWithText(value).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.record_undo)).performClick()
        val resetValue = compose.activity.getString(R.string.record_index_value, 0.0)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(resetValue)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(label(R.string.nav_home)).performClick()
        compose.onNodeWithText(label(R.string.no_records)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.record_now)).assertIsEnabled()
    }

    @Test
    fun calendarCanReturnToTheCurrentMonth() {
        compose.onNodeWithText(label(R.string.nav_calendar)).performClick()
        val today = compose.onNodeWithText(label(R.string.today))
        today.assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.next_month)).performClick()
        today.assertIsDisplayed().performClick()
        today.assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.previous_month)).performClick()
        today.assertIsDisplayed()
        val grid = compose.onNode(hasScrollToIndexAction() and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        grid.performTouchInput { swipeLeft() }
        today.assertDoesNotExist()
        grid.performTouchInput { swipeRight() }
        today.assertIsDisplayed()
    }

    @Test
    fun statisticsUpdatesTheEmptyStateForTheSelectedDistribution() {
        compose.onNodeWithText(label(R.string.nav_statistics)).performClick()
        compose.onNodeWithText(label(R.string.record_undone)).assertDoesNotExist()
        val title = hasText(label(R.string.nav_statistics))
        val list = compose.onNode(hasScrollToIndexAction() and hasAnySibling(title or hasAnyDescendant(title)))
        // Scroll past the chip so the bottom bar cannot intercept it during a tab transition.
        list.performScrollToNode(hasText(label(R.string.weekday_empty)))
        compose.onNodeWithText(label(R.string.weekday_empty)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.hour_distribution)).assertIsDisplayed()
            .performClick().assertIsSelected()
        list.performScrollToNode(hasText(label(R.string.hour_empty)))
        compose.onNodeWithText(label(R.string.hour_empty)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.weekday_distribution)).performClick().assertIsSelected()
        compose.onNodeWithText(label(R.string.hour_distribution)).performClick().assertIsSelected()
        compose.onNodeWithText(label(R.string.hour_empty)).assertIsDisplayed()
    }

    @Test
    fun mainTabsSlideThroughIntermediatePagesAndSettleOnSelection() {
        compose.onNodeWithText(label(R.string.since_last_record)).assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(label(R.string.settings)).performClick()
            compose.mainClock.advanceTimeBy(112)
            compose.onNodeWithText(label(R.string.since_last_record)).assertIsDisplayed()
            compose.onNodeWithContentDescription(label(R.string.next_month)).assertExists()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithText(label(R.string.color_scheme)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.since_last_record)).assertDoesNotExist()
            compose.onNodeWithText(label(R.string.nav_home)).performClick()
            compose.mainClock.advanceTimeBy(600)
            compose.onNodeWithText(label(R.string.since_last_record)).assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun colorSchemeOpensOptionsFromOneSettingsRow() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        compose.onNodeWithText(label(R.string.color_scheme)).performClick()
        compose.onNodeWithContentDescription(label(R.string.accent_preview)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.accent_apply)).assertIsDisplayed()
        pressBack()
        compose.onNodeWithContentDescription(label(R.string.accent_preview)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.color_scheme)).assertIsDisplayed()
    }

    @Test
    fun aboutShowsTheCurrentReleaseAndOpensTheChangelog() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        compose.onNode(hasScrollToIndexAction() and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasText(label(R.string.about)))
        val homeTab = compose.onNodeWithText(label(R.string.nav_home))
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(label(R.string.about)).performClick()
            compose.mainClock.advanceTimeBy(80)
            homeTab.assertIsDisplayed()
            compose.mainClock.advanceTimeBy(400)
            homeTab.assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.changelog)).performClick()
        compose.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
        val assets = compose.activity.assets
        val groups = assets.open("CHANGELOG.txt").bufferedReader().use {
            parseChangelog(it.readText())
        }
        val latest = groups.values.first().first()
        compose.onNodeWithText(latest.changes.first()).assertIsDisplayed()
        compose.onNodeWithText(latest.version).performClick()
        compose.onNodeWithText(latest.changes.first()).assertDoesNotExist()
        val stage = compose.onNodeWithText(label(when (groups.keys.first()) {
            ReleaseStage.Stable -> R.string.changelog_stable
            ReleaseStage.Beta -> R.string.changelog_beta
            ReleaseStage.Alpha -> R.string.changelog_alpha
        }))
        stage.performClick()
        compose.onNodeWithText(latest.version).assertDoesNotExist()
        stage.performClick()
        groups.values.first().getOrNull(1)?.let { older ->
            compose.onNodeWithText(older.version).performClick()
            compose.onNodeWithText(older.changes.first()).assertIsDisplayed()
            compose.onNodeWithText(older.version).performClick()
        }
        compose.onNodeWithText(latest.version).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(latest.changes.last()))
        compose.onNodeWithText(latest.changes.last()).assertIsDisplayed()
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        compose.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
    }

    private fun label(@StringRes id: Int): String = compose.activity.getString(id)
}
