package io.github.zaza2h.hitgum

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test

class DaymarkNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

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
        compose.onNodeWithContentDescription(label(R.string.next_month)).performClick()
        val currentMonth = label(R.string.return_to_current_month)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(currentMonth))
        compose.onNodeWithText(currentMonth).performClick()
        compose.onNodeWithText(currentMonth).assertIsNotEnabled()
    }

    @Test
    fun statisticsUpdatesTheEmptyStateForTheSelectedDistribution() {
        compose.onNodeWithText(label(R.string.nav_statistics)).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(label(R.string.hour_distribution)))
        compose.onNodeWithText(label(R.string.hour_distribution)).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(label(R.string.hour_empty)))
        compose.onNodeWithText(label(R.string.hour_empty)).assertIsDisplayed()
    }

    @Test
    fun mainTabsReplaceThePreviousPageWithoutAContentAnimation() {
        compose.onNodeWithText(label(R.string.since_last_record)).assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(label(R.string.settings)).performClick()
            // Allow NavHost to dispose its previous entry after the new destination is laid out.
            compose.mainClock.advanceTimeBy(96)
            compose.onNodeWithText(label(R.string.color_scheme)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.since_last_record)).assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun colorSchemeOpensOptionsFromOneSettingsRow() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        compose.onNodeWithText(label(R.string.color_scheme)).performClick()
        compose.onNodeWithText(label(R.string.color_scheme_system_summary)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.color_scheme_daymark_summary)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.cancel)).performClick()
        compose.onNodeWithText(label(R.string.cancel)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.color_scheme)).assertIsDisplayed()
    }

    @Test
    fun aboutShowsTheCurrentReleaseAndOpensTheChangelog() {
        compose.onNodeWithText(label(R.string.settings)).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(label(R.string.about)))
        compose.onNodeWithText(label(R.string.about)).performClick()
        val versionLabel = compose.activity.getString(R.string.version_label, BuildConfig.VERSION_NAME)
        compose.onNodeWithText(versionLabel).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.changelog)).performClick()
        compose.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        compose.onNodeWithText(versionLabel).assertIsDisplayed()
    }

    private fun label(@StringRes id: Int): String = compose.activity.getString(id)
}
