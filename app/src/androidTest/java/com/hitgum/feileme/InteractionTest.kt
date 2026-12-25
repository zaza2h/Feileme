package com.hitgum.feileme

import android.app.Application
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.*
import com.hitgum.feileme.feature.settings.*
import com.hitgum.feileme.ui.theme.*
import java.io.File
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class InteractionTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val name = "${UUID.randomUUID()}.db"
    private val store = RecordStore(app, name)
    private val transfer = RecordTransfer(app, store)
    private fun text(id: Int) = compose.onNodeWithText(app.getString(id))
    private fun tap(id: Int) = text(id).performClick()
    private fun described(id: Int) = compose.onNodeWithContentDescription(app.getString(id))
    private fun awaitText(id: Int) {
        compose.waitUntil(5000) {
            compose.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Before fun open() {
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                FeilemeApp(72, {}, ThemeMode.SYSTEM, {}, true, {}, PaletteSettings(), {}, store)
                TransferDialog(transfer) {}
            }
        }
        compose.waitUntil(5000) { store.records.value != null }
        compose.waitForIdle()
    }

    @After fun close() {
        store.close()
        app.deleteDatabase(name)
    }

    @Test fun finishPausedTimerFromShortcutAndFindItInHistory() {
        val clock = TimerClock.now(app)
        kotlinx.coroutines.runBlocking {
            store.updateTimer(null, TimerAction.Start, clock.copy(ticks = clock.ticks - 61230))
            store.updateTimer(store.stopwatch.value, TimerAction.Pause, clock)
        }
        compose.onNodeWithContentDescription("计时").performClick()
        compose.onNodeWithText("已暂停").assertIsDisplayed()
        compose.onNodeWithText("结束").performClick()
        compose.waitUntil(5000) { store.controller.timerFinish.value?.record != null }
        compose.onNodeWithText("准备计时").assertDoesNotExist()
        compose.onNodeWithText("上次时长").assertExists()
        compose.onAllNodesWithText("—").assertCountEquals(3)
        compose.onNodeWithText("已暂停").assertExists()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithText("准备计时").assertIsDisplayed()
        compose.onNodeWithText("结束").assertDoesNotExist()
        compose.onAllNodesWithText("01:01").assertCountEquals(3)
        compose.onNodeWithContentDescription("计时历史").performClick()
        compose.onNodeWithText("01:01.23").assertIsDisplayed()
        assertEquals(61230L, store.records.value!!.single().durationMs)
        assertEquals(null, store.stopwatch.value)
    }

    @Test fun timerSummaryUsesOnlyCompletedTimedRecords() {
        val durations = listOf(7200000L, 60000L, null)
        kotlinx.coroutines.runBlocking {
            store.merge(durations.mapIndexed { index, duration ->
                FeilemeRecord(0, Instant.ofEpochMilli(index.toLong()), durationMs = duration)
            })
        }
        compose.onNodeWithContentDescription("计时").performClick()
        compose.onNodeWithText("01:00").assertExists()
        compose.onNodeWithText("1:00:30").assertExists()
        compose.onNodeWithText("2:00:00").assertExists()
    }

    @Test fun rapidSaveKeepsBothEntriesWithoutQuickDelete() {
        val additions = List(2) { FeilemeRecord(0, Instant.EPOCH) }
        val edit = RecordEdit(RecordType.MASTURBATION, Instant.EPOCH, java.time.ZoneOffset.UTC, 2,
            RecordChange(additions, emptyList()))
        compose.runOnIdle {
            store.controller.save(edit)
            store.controller.save(edit.copy())
        }
        compose.waitUntil(5000) { !store.controller.saving.value && store.controller.feedback.value == null }
        assertEquals(2, store.records.value!!.size)
        tap(R.string.settings)
        text(R.string.record_delete).assertDoesNotExist()
        assertEquals(2, store.records.value!!.size)
    }

    @Test fun changingOrReducingExistingRecordsDoesNotOfferDeletion() {
        val edit = RecordEdit(RecordType.MASTURBATION, Instant.EPOCH, java.time.ZoneOffset.UTC, 1)
        val original = kotlinx.coroutines.runBlocking { store.edit(edit).added.single() }
        val replacement = FeilemeRecord(0, Instant.ofEpochMilli(1000))
        fun save(change: RecordChange) {
            compose.runOnIdle {
                store.controller.save(edit.copy(delta = change.added.size - change.removed.size, changes = change))
            }
            compose.waitUntil(5000) { !store.controller.saving.value }
            text(R.string.record_edited).assertDoesNotExist()
            text(R.string.record_delete).assertDoesNotExist()
        }
        save(RecordChange(listOf(replacement), listOf(original)))
        val updated = store.records.value!!.single()
        assertEquals(replacement.time, updated.time)
        save(RecordChange(emptyList(), listOf(updated)))
        assertTrue(store.records.value!!.isEmpty())
    }

    @Test fun repeatedSettingsClicksOnlyNavigateOneLevel() {
        fun doubleClick(node: SemanticsNodeInteraction) {
            // Dispatch both clicks before Compose can remove the outgoing page.
            node.performSemanticsAction(SemanticsActions.OnClick) { click ->
                click()
                click()
            }
        }
        fun openTwice(id: Int) {
            compose.onNode(hasScrollToIndexAction() and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .performScrollToNode(hasText(app.getString(id)))
            doubleClick(text(id))
        }
        tap(R.string.settings)
        openTwice(R.string.data_management)
        text(R.string.backup_now).assertIsDisplayed()
        described(R.string.back).performClick()
        described(R.string.back).assertDoesNotExist()
        openTwice(R.string.about)
        openTwice(R.string.changelog)
        described(R.string.back).performClick()
        text(R.string.about).assertIsDisplayed()
        doubleClick(described(R.string.back))
        described(R.string.back).assertDoesNotExist()
        openTwice(R.string.about)
        text(R.string.about_app_summary).assertIsDisplayed()
    }

    @Test fun timelineMovesContinuouslyAndDoesNotCoverTheRecordButton() {
        val clock = compose.mainClock
        val open = described(R.string.expand_timeline)
        val close = described(R.string.collapse_timeline)
        val initial = open.fetchSemanticsNode().boundsInRoot
        val title = text(R.string.record_index_timeline)
        val button = text(R.string.record_now)
        clock.autoAdvance = false
        try {
            var last = initial
            for (expanding in listOf(true, false)) {
                val action = if (expanding) close else open
                if (expanding) open.performClick() else close.performClick()
                repeat(20) {
                    clock.advanceTimeBy(32)
                    val bounds = action.fetchSemanticsNode().boundsInRoot
                    val delta = if (expanding) last.width - bounds.width else bounds.width - last.width
                    assertTrue("Unexpected width change: $last → $bounds", delta in -1f..initial.width * .25f)
                    assertTrue(kotlin.math.abs(bounds.center.x - initial.center.x) <= 1f)
                    if (title.isDisplayed()) {
                        assertTrue(title.fetchSemanticsNode().boundsInRoot.top >= bounds.bottom)
                        button.assertIsNotDisplayed()
                    }
                    if (button.isDisplayed() && (expanding || bounds.width < initial.width)) {
                        button.assertIsNotEnabled()
                    }
                    last = bounds
                }
            }
            assertEquals(initial, last)
            button.assertIsEnabled()
        } finally {
            clock.autoAdvance = true
        }
    }

    @Test fun reverseAndLeaveMidTransition() {
        val open = described(R.string.expand_timeline)
        val close = described(R.string.collapse_timeline)
        val initial = open.fetchSemanticsNode().boundsInRoot
        val clock = compose.mainClock
        clock.autoAdvance = false
        try {
            for (delay in listOf(80L, 180L, 320L)) {
                open.performClick()
                clock.advanceTimeBy(delay)
                close.performClick()
                clock.advanceTimeBy(64)
                open.performClick()
                clock.advanceTimeBy(delay)
                tap(R.string.nav_calendar)
                clock.advanceTimeBy(128)
                tap(R.string.nav_home)
                clock.advanceTimeBy(1000)
                text(R.string.record_index_timeline).assertDoesNotExist()
                text(R.string.record_now).assertIsDisplayed().assertIsEnabled()
                assertEquals(initial, open.fetchSemanticsNode().boundsInRoot)
            }
        } finally {
            clock.autoAdvance = true
        }
        open.performClick()
        text(R.string.record_index_timeline).assertIsDisplayed()
        text(R.string.record_now).assertDoesNotExist()
        close.performClick()
        text(R.string.record_now).assertIsEnabled()
    }

    private fun dayCount(count: Int) = compose.onNode(
        hasText(app.getString(R.string.masturbation)) and hasText(app.getString(R.string.record_count, count))
    ).performScrollTo().assertIsDisplayed()

    private fun score(value: Double) {
        tap(R.string.nav_statistics)
        compose.onNodeWithText(app.getString(R.string.record_index_value, value)).assertIsDisplayed()
    }

    @Test fun longPressRemovesOnlySelectedSavedRowsAfterConfirmation() {
        val zone = java.time.ZoneId.systemDefault()
        val start = java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant()
        val original = kotlinx.coroutines.runBlocking {
            store.edit(RecordEdit(RecordType.MASTURBATION, start, zone, 101)).added.sortedBy { it.id }
        }
        tap(R.string.nav_calendar)
        fun openList() {
            dayCount(101).performClick()
            compose.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog()))
                .performScrollToIndex(82)
        }
        fun select(number: Int) {
            val row = compose.onNodeWithText(app.getString(R.string.entry_number, number))
            row.assertIsDisplayed().performTouchInput { longClick() }
            row.assertIsSelected()
            compose.onNodeWithText(app.getString(R.string.entry_confirm_delete, number)).assertIsDisplayed()
            text(R.string.record_save).assertDoesNotExist()
        }
        fun remove83() {
            select(83)
            tap(R.string.record_delete)
            text(R.string.record_delete).assertDoesNotExist()
        }
        openList()
        select(84)
        compose.onNodeWithContentDescription(app.getString(R.string.record_count, 101)).assertExists()
        tap(R.string.cancel)
        text(R.string.record_save).assertIsNotEnabled()
        remove83()
        select(84)
        tap(R.string.cancel)
        text(R.string.record_save).assertIsEnabled()
        compose.onNodeWithContentDescription(app.getString(R.string.record_count, 100)).assertExists()
        tap(R.string.cancel)
        assertEquals(original, store.records.value)
        openList()
        remove83()
        remove83()
        compose.onNodeWithContentDescription(app.getString(R.string.record_count, 99)).assertExists()
        tap(R.string.record_save)
        compose.waitUntil(5000) { store.records.value!!.size == 99 }
        dayCount(99)
        assertEquals(original.take(82) + original.drop(84), kotlinx.coroutines.runBlocking { store.refresh() })
    }

    @Test fun editDeleteAndImportUpdateAllTabs() {
        tap(R.string.nav_calendar)
        dayCount(0).performClick()
        described(R.string.increase_record).performClick()
        tap(R.string.record_save)
        compose.waitUntil(5000) { store.records.value!!.size == 1 }
        text(R.string.record_edited).assertDoesNotExist()
        dayCount(1)
        tap(R.string.nav_home)
        compose.onAllNodesWithText(app.getString(R.string.gap_same_day)).onFirst().assertIsDisplayed()
        score(3.0)
        text(R.string.record_delete).assertDoesNotExist()
        tap(R.string.nav_calendar)
        dayCount(1).performClick()
        compose.onNodeWithText(app.getString(R.string.entry_number, 1)).performTouchInput { longClick() }
        tap(R.string.record_delete)
        tap(R.string.record_save)
        compose.waitUntil(5000) { store.records.value!!.isEmpty() }
        score(0.0)
        tap(R.string.nav_home)
        text(R.string.no_records).assertIsDisplayed()
        tap(R.string.nav_calendar)
        dayCount(0)

        val file = File.createTempFile("interaction", ".csv", app.cacheDir)
        try {
            val row = FeilemeRecord(0, Instant.ofEpochMilli(System.currentTimeMillis()))
            file.outputStream().use { RecordCsv.write(listOf(row, row), it) }
            compose.runOnIdle { transfer.preview(Uri.fromFile(file)) }
            awaitText(R.string.merge_records)
            val importDialog = compose.onNode(isDialog()).fetchSemanticsNode().id
            tap(R.string.merge_records)
            compose.waitUntil(5000) { transfer.state is TransferState.Result }
            assertEquals(importDialog, compose.onNode(isDialog()).fetchSemanticsNode().id)
            compose.onNodeWithText(app.getString(R.string.import_success, 2)).assertIsDisplayed()
            tap(android.R.string.ok)
            dayCount(2)
            tap(R.string.nav_home)
            text(R.string.record_just_now).assertIsDisplayed()
            score(6.0)
        } finally {
            file.delete()
        }
    }
}
