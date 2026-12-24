package com.hitgum.feileme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.TimePrecision
import androidx.compose.runtime.mutableStateListOf
import com.hitgum.feileme.feature.calendar.CalendarScreen
import com.hitgum.feileme.feature.calendar.EditCountDialog
import com.hitgum.feileme.ui.components.FeilemeHaptics
import com.hitgum.feileme.ui.components.Haptic
import com.hitgum.feileme.ui.components.LocalHaptics
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.Clock
import java.time.LocalDate
import androidx.compose.ui.test.assertIsNotEnabled
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CalendarLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun deletionColorSpreadsFromTouchThenFillsRow() {
        var timeout = 0L
        val day = LocalDate.of(2026, 12, 16)
        val now = day.atTime(13, 0).toInstant(ZoneOffset.UTC)
        compose.setContent {
            timeout = LocalViewConfiguration.current.longPressTimeoutMillis
            FeilemeTheme(dynamicColor = false) {
                EditCountDialog(RecordType.MASTURBATION, day, day,
                    listOf(FeilemeRecord(1L, now)), true, {}, ZoneOffset.UTC,
                    Clock.fixed(now, ZoneOffset.UTC)) {}
            }
        }
        val row = compose.onNodeWithText("第 1 次")
        fun samples() = row.captureToImage().toPixelMap().let {
            it[it.width / 6, it.height / 6] to it[it.width * 5 / 6, it.height / 6]
        }
        // Compare tint so the platform press overlay and rounding don't affect the check.
        fun Color.redTint() = red - green
        val idle = samples()
        compose.mainClock.autoAdvance = false
        try {
            row.performTouchInput { down(percentOffset(.16f, .5f)) }
            compose.mainClock.advanceTimeBy(timeout + 112)
            row.assertIsSelected()
            val middle = samples()
            org.junit.Assert.assertTrue(middle.first.redTint() > middle.second.redTint() + .04f)
            row.performTouchInput { up() }
            compose.mainClock.advanceTimeBy(600)
            val filled = samples()
            assertEquals(filled.first.redTint(), filled.second.redTint(), .015f)
            org.junit.Assert.assertTrue(filled.second.redTint() > idle.second.redTint() + .04f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText("取消").performClick()
        assertEquals(idle.first.redTint(), samples().first.redTint(), .015f)
    }

    @Test fun calendarButtonsShareWidthOnPressAndResetOnCancelOrRelease() {
        compose.setContent {
            FeilemeTheme(dynamicColor = false) { CalendarScreen(today = LocalDate.of(2026, 12, 1)) }
        }
        val week = compose.onNodeWithText("周")
        val month = compose.onNodeWithText("月")
        val year = compose.onNodeWithText("年")
        fun widths() = listOf(week, month, year).map { it.fetchSemanticsNode().boundsInRoot.width }
        val initial = widths()
        month.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400)
        val middle = widths()
        org.junit.Assert.assertTrue(middle[1] > initial[1] && middle[0] < initial[0])
        assertEquals(middle[0], middle[2], 2f)
        month.performTouchInput { cancel() }
        assertEquals(initial, widths())
        week.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400)
        val edge = widths()
        org.junit.Assert.assertTrue(edge[0] > initial[0] && edge[1] < initial[1])
        assertEquals(initial[2], edge[2], 1f)
        week.performTouchInput { up() }
        week.assertIsSelected()
        assertEquals(initial, widths())
    }

    @Test
    fun largeCountDialogKeepsControlsStableAtTen() {
        val day = LocalDate.of(2026, 12, 16)
        var saved = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FeilemeTheme(dynamicColor = false) {
                    val now = day.atTime(13, 0).toInstant(ZoneOffset.UTC)
                    EditCountDialog(RecordType.MASTURBATION, day, day,
                        List(9) { FeilemeRecord(it + 1L, now) }, true, {}, ZoneOffset.UTC,
                        Clock.fixed(now, ZoneOffset.UTC)) { saved = it.size - 9 }
                }
            }
        }
        compose.onNodeWithText("今天（12月16日）").assertIsDisplayed()
        val plus = compose.onNodeWithContentDescription("增加一次")
        val before = plus.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        plus.performClick()
        compose.onNodeWithContentDescription("10 次").assertIsDisplayed()
        assertEquals(before, plus.fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText("保存").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, saved) }
    }

    @Test
    fun todayRecordsStayInPlaceAcrossFourFiveAndSixWeekMonths() {
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(today = LocalDate.of(2021, 2, 1))
            }
        }
        val heading = compose.onNodeWithText("今日记录")
        val top = heading.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        for (month in 3..5) {
            compose.onNodeWithContentDescription("下个月").performClick()
            compose.onNodeWithText("2021年${month}月").assertIsDisplayed()
            assertEquals(top, heading.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top)
        }
    }

    private fun addOne(label: String) {
        compose.onNodeWithText(label).performScrollTo().performClick()
        compose.onNodeWithContentDescription("增加一次").performClick()
        compose.onNodeWithText("保存").performClick()
    }

    @Test fun countAndTimeEditorsKeepOneDialogAcrossRepeatedSwitches() {
        val day = LocalDate.of(2026, 1, 1)
        val now = day.atTime(16, 0).toInstant(ZoneOffset.UTC)
        val record = FeilemeRecord(42, now)
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                EditCountDialog(record.type, day, day, listOf(record), true,
                    { error("Closing the time editor must keep the count editor open") },
                    ZoneOffset.UTC, Clock.fixed(now, ZoneOffset.UTC)) {}
            }
        }
        fun dialogId() = compose.onNode(isDialog()).fetchSemanticsNode().id
        val original = dialogId()
        repeat(3) {
            compose.onNodeWithText("16:00").performClick()
            compose.onNodeWithText("第 1 次的时间").assertIsDisplayed()
            assertEquals(original, dialogId())
            compose.onNodeWithText(if (it == 1) "确定" else "取消").performClick()
            compose.onNodeWithText("16:00").assertIsDisplayed()
            assertEquals(original, dialogId())
        }
    }

    @Test fun editTimeAndDiscardTemporaryAdditions() {
        val day = LocalDate.of(2026, 1, 1)
        val now = day.atTime(16, 0).toInstant(ZoneOffset.UTC)
        val record = FeilemeRecord(42, now)
        var saved = emptyList<FeilemeRecord>()
        val events = mutableListOf<Haptic>()
        val haptics = FeilemeHaptics(perform = { events.add(it) })
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                FeilemeTheme(dynamicColor = false) {
                    EditCountDialog(record.type, day, day, listOf(record), true, {}, ZoneOffset.UTC,
                        Clock.fixed(now, ZoneOffset.UTC)) { saved = it }
                }
            }
        }
        compose.onNodeWithText("16:00").performClick()
        compose.onNodeWithText("大概时间").performClick()
        compose.onNodeWithText("小时").performTextReplacement("19")
        compose.onNodeWithText("确定").assertIsNotEnabled()
        compose.onNodeWithText("小时").performTextReplacement("14")
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("14 点左右").assertIsDisplayed()
        compose.onNodeWithContentDescription("增加一次").performClick()
        compose.onNodeWithText("时间未知").performClick()
        compose.onNodeWithText("模糊时段").performClick()
        compose.onNodeWithText("下午", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("下午").assertIsDisplayed()
        compose.onNodeWithContentDescription("减少一次").performClick()
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle {
            assertEquals(42L, saved.single().id)
            assertEquals(listOf(Haptic.Tick, Haptic.Tick), events)
            assertEquals(TimePrecision.HOUR, saved.single().precision)
            assertEquals(14, saved.single().local(ZoneOffset.UTC).hour)
        }
    }

    @Test
    fun addBothTypesForTodayWhileViewingLastYear() {
        val today = LocalDate.of(2026, 1, 1)
        val time = today.atStartOfDay(ZoneOffset.UTC).toInstant()
        val records = mutableStateListOf(FeilemeRecord(1, time.minusSeconds(1)), FeilemeRecord(2, time))
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(records = records.toList(), today = today, zone = ZoneOffset.UTC,
                    onRecord = { records.add(it.changes!!.added.single().copy(id = records.size + 1L)) })
            }
        }
        compose.onNodeWithContentDescription("上个月").performClick()
        compose.onNodeWithText("2025年12月").assertIsDisplayed()
        compose.onNodeWithText("0 次").performScrollTo().assertIsDisplayed()
        addOne("打胶")
        addOne("遗精")
        compose.onNodeWithText("2 次").assertIsDisplayed()
        compose.onNodeWithText("1 次").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(RecordType.MASTURBATION, records[2].type)
            assertEquals(RecordType.NOCTURNAL_EMISSION, records[3].type)
        }
    }

    @Test
    fun editPreviousYearAndReturnToToday() {
        val today = LocalDate.of(2026, 1, 1)
        val zone = ZoneOffset.ofHours(8)
        val records = mutableStateListOf<FeilemeRecord>()
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(records = records.toList(), today = today, zone = zone,
                    clock = Clock.fixed(today.atTime(12, 30).toInstant(zone), zone),
                    onRecord = { edit ->
                        val change = requireNotNull(edit.changes)
                        records.removeAll(change.removed)
                        change.added.forEach { records.add(it.copy(id = records.size + 1L)) }
                    })
            }
        }
        compose.onNodeWithContentDescription("2026 年 1 月 2 日，周五").assertIsNotEnabled()
        compose.onNodeWithContentDescription("上个月").performClick()
        compose.onNodeWithContentDescription("2025 年 12 月 31 日，周三").performClick().assertIsSelected()
        compose.onNodeWithText("2025年12月31日记录").assertIsDisplayed()
        addOne("遗精")
        compose.onNodeWithText("1 次").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(today.minusDays(1), records.single().local(zone).toLocalDate())
            assertEquals(TimePrecision.UNKNOWN, records.single().precision)
            assertEquals(RecordType.NOCTURNAL_EMISSION, records.single().type)
        }
        compose.onNodeWithText("遗精").performClick()
        compose.onNodeWithText("修改遗精次数").assertIsDisplayed()
        compose.onNodeWithText("2025年12月31日").assertIsDisplayed()
        val save = compose.onNodeWithText("保存").assertIsNotEnabled()
        val before = save.fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithContentDescription("减少一次").performClick().assertIsNotEnabled()
        compose.onNodeWithText("将减少 1 次").assertIsDisplayed()
        assertEquals(before, save.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertEquals(1, records.size) }
        compose.onNodeWithText("遗精").performClick()
        compose.onNodeWithContentDescription("增加一次").performClick()
        compose.onNodeWithContentDescription("增加一次").performClick()
        compose.onNodeWithText("将增加 2 次").assertIsDisplayed()
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle { assertEquals(3, records.size) }
        compose.onNodeWithText("遗精").performClick()
        repeat(2) { compose.onNodeWithContentDescription("减少一次").performClick() }
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle { assertEquals(1, records.size) }
        compose.onNodeWithText("今天").performScrollTo().performClick()
        compose.onNodeWithText("今日记录").performScrollTo().assertIsDisplayed()
        addOne("打胶")
        compose.runOnIdle {
            assertEquals(2, records.size)
            assertEquals(TimePrecision.UNKNOWN, records.last().precision)
            assertEquals(today, records.last().local(zone).toLocalDate())
        }
    }

    @Test
    fun mixedDayShowsSeparateCountsAndKeepsNeighborAligned() {
        val date = LocalDate.of(2026, 12, 4)
        val instant = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        val records = listOf(FeilemeRecord(1, instant), FeilemeRecord(2, instant),
            FeilemeRecord(3, instant, RecordType.NOCTURNAL_EMISSION))
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(records = records, today = date.plusDays(1), zone = ZoneOffset.UTC)
            }
        }
        val mixed = compose.onNodeWithContentDescription("2026 年 12 月 4 日，周五，打胶 2 次，遗精 1 次")
        val plain = compose.onNodeWithContentDescription("2026 年 12 月 3 日，周四")
        mixed.performClick().assertIsSelected()
        assertEquals(plain.fetchSemanticsNode().boundsInRoot.top, mixed.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("2 次").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1 次").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun filtersFollowWeekAndYearAndUpdateSelectedPoint() {
        val date = LocalDate.of(2026, 1, 1)
        val time = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        val records = listOf(
            FeilemeRecord(1, time), FeilemeRecord(2, time),
            FeilemeRecord(3, time, RecordType.NOCTURNAL_EMISSION),
            FeilemeRecord(4, time.minusSeconds(1), RecordType.NOCTURNAL_EMISSION)
        )
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(records = records, today = date, zone = ZoneOffset.UTC)
            }
        }
        compose.onNodeWithText("周").performClick()
        compose.onNodeWithText("全周打胶总计").assertIsDisplayed()
        compose.onNodeWithText("2 次").assertIsDisplayed()
        val chart = compose.onNodeWithContentDescription("1月1日 周四", substring = true)
        chart.performTouchInput { click(center) }
        compose.onNodeWithText("2 次").assertIsDisplayed()
        compose.onNodeWithText("遗精").performClick().assertIsSelected()
        compose.onNodeWithText("1 次").assertIsDisplayed()
        chart.performTouchInput { click(center) }
        compose.onNodeWithText("2 次").assertIsDisplayed()
        compose.onNodeWithText("年").performClick()
        compose.onNodeWithText("遗精").assertIsSelected()
        compose.onNodeWithText("1 次").assertIsDisplayed()
        compose.onNodeWithText("打胶").performClick().assertIsSelected()
        compose.onNodeWithText("2 次").assertIsDisplayed()
        compose.onNodeWithText("全部").performClick().assertIsSelected()
        compose.onNodeWithText("全年打胶总计").assertIsDisplayed()
        compose.onNodeWithText("2 次").assertIsDisplayed()
    }

    @Test
    fun chartsSwitchPeriodsAndReturnToTheMonthGrid() {
        val date = LocalDate.of(2026, 1, 1)
        val records = listOf(date.minusDays(1), date, date).mapIndexed { index, day ->
            FeilemeRecord(index.toLong(), day.atStartOfDay(ZoneOffset.UTC).toInstant())
        }
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(records = records, today = date, zone = ZoneOffset.UTC)
            }
        }
        compose.onNodeWithText("月").assertIsSelected()
        compose.onNodeWithText("周").performClick().assertIsSelected()
        compose.onNodeWithText("12月29日 – 1月4日").assertIsDisplayed()
        compose.onNodeWithText("3 次").assertIsDisplayed()
        val chart = compose.onNodeWithContentDescription("1月1日 周四", substring = true)
        chart.performTouchInput { click(center) }
        compose.onNodeWithText("1月1日 周四").assertIsDisplayed()
        compose.onNodeWithText("2 次").assertIsDisplayed()
        chart.performTouchInput { click(center) }
        compose.onNodeWithText("3 次").assertIsDisplayed()
        compose.onNodeWithContentDescription("下一周").performClick()
        compose.onNodeWithText("该时段尚未开始").assertIsDisplayed()
        compose.onNodeWithText("本周").performClick()
        compose.onNodeWithText("年").performClick().assertIsSelected()
        compose.onNodeWithText("2 次").assertIsDisplayed()
        compose.onNodeWithContentDescription("上一年").performClick()
        compose.onNodeWithText("1 次").assertIsDisplayed()
        compose.onNodeWithText("今年").performClick()
        compose.onNodeWithText("月").performClick().assertIsSelected()
        compose.onNodeWithText("2026年1月").assertIsDisplayed()
    }

    @Test
    fun jumpToYearAndMonthOrCancel() {
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                CalendarScreen(today = LocalDate.of(2026, 12, 15))
            }
        }
        val heading = compose.onNodeWithText("今日记录")
        val top = heading.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        fun assertHeadingStable() {
            assertEquals(top, heading.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top)
        }
        compose.onNodeWithText("2026年12月").performClick()
        assertHeadingStable()
        compose.onNodeWithText("12月").assertIsSelected()
        compose.onNodeWithText("2026年").performClick()
        assertHeadingStable()
        compose.onNodeWithText("2026").assertIsSelected()
        compose.onNodeWithText("2020–2029").assertIsDisplayed()
        compose.onNodeWithContentDescription("上十年").performClick()
        compose.onNodeWithText("2010–2019").assertIsDisplayed()
        compose.onNodeWithContentDescription("下十年").performClick()
        compose.onNodeWithText("2024").performClick()
        assertHeadingStable()
        compose.onNodeWithText("2024年").assertIsDisplayed()
        compose.onNodeWithContentDescription("2024年2月").performClick()
        assertHeadingStable()
        compose.onNodeWithContentDescription("2024 年 2 月 29 日，周四").assertIsDisplayed()
        compose.onNodeWithText("2024年2月").assertIsDisplayed()
        compose.onNodeWithText("今天").performClick()
        compose.onNodeWithText("2026年12月").assertIsDisplayed()
    }

    @Test
    fun largeTextKeepsDatesAlignedAndTodayAcrossJanuary() {
        val today = LocalDate.of(2026, 1, 15)
        val record = FeilemeRecord(1, today.atStartOfDay(ZoneOffset.UTC).toInstant())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FeilemeTheme(dynamicColor = false) {
                    Box(Modifier.width(360.dp)) {
                        CalendarScreen(records = listOf(record), today = today, zone = ZoneOffset.UTC)
                    }
                }
            }
        }
        val marked = compose.onNodeWithContentDescription("今天，2026 年 1 月 15 日，周四，打胶 1 次")
        val plain = compose.onNodeWithContentDescription("2026 年 1 月 16 日，周五")
        assertEquals(marked.fetchSemanticsNode().boundsInRoot.top, plain.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithContentDescription("上个月").performClick()
        compose.onNodeWithText("2025年12月").assertIsDisplayed()
        compose.onNodeWithText("今天").assertIsDisplayed()
        compose.onNodeWithText("1 次").performScrollTo().assertIsDisplayed()
    }
}
