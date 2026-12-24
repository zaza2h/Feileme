package com.hitgum.feileme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import com.hitgum.feileme.feature.statistics.ExperienceWave
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.feature.statistics.StatisticsScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test

class StatisticsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val periods = listOf("近 7 天", "近 30 天", "近 12 个月")

    @Test fun experienceWaveGrowsAndKeepsTheTrackAndStopVisible() {
        val fraction = mutableFloatStateOf(0f)
        compose.setContent {
            ExperienceWave(fraction.floatValue, Modifier.width(224.dp).background(Color.White), Color.Black)
        }
        fun image() = compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(fraction.floatValue, 0f..1f)))
            .captureToImage().toPixelMap()
        val empty = image()
        val end = empty.width - empty.height / 5
        val center = empty.height / 2
        org.junit.Assert.assertTrue(empty[end, center].red < .2f)
        org.junit.Assert.assertTrue(empty[empty.width / 4, center].red > .5f)
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { fraction.floatValue = .5f }
            compose.mainClock.advanceTimeBy(500)
            val half = image()
            fun hasWave(from: Int, to: Int) = (from until to).any { half[it, half.height / 4].red < .2f }
            org.junit.Assert.assertTrue(hasWave(0, half.width / 2))
            // The round cap extends one stroke radius past the progress boundary.
            org.junit.Assert.assertFalse(hasWave(half.width / 2 + half.height / 2, half.width))
            // A half-cycle later the crests should have moved, with the track unchanged.
            compose.mainClock.advanceTimeBy(700)
            val after = image()
            val y = half.height / 4
            org.junit.Assert.assertTrue((0 until half.width / 2).any {
                half[it, y].red < .2f && after[it, y].red > .8f
            })
            org.junit.Assert.assertEquals(half[end, center], after[end, center])
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.runOnIdle { fraction.floatValue = .98f }
        val almostFull = image()
        org.junit.Assert.assertTrue(almostFull[end, center].red < .2f)
        compose.runOnIdle { fraction.floatValue = 1f }
        val full = image()
        org.junit.Assert.assertTrue((0 until full.height).any { full[end, it].red < .2f })
    }

    private fun showTrend(fontScale: Float, width: Int = 360) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FeilemeTheme(dynamicColor = false) { StatisticsScreen(Modifier.width(width.dp)) }
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(periods.last()))
    }

    @Test fun largeHistoryReusesResultAfterLeavingPage() {
        val day = LocalDate.of(2026, 12, 19)
        val zone = ZoneOffset.UTC
        val rows = List(500) { FeilemeRecord(it.toLong(), day.atStartOfDay().toInstant(zone)) }
        val visible = androidx.compose.runtime.mutableStateOf(true)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val cached = lazy {
            calls.incrementAndGet()
            com.hitgum.feileme.feature.statistics.Statistics(rows, day, zone)
        }
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                if (visible.value) StatisticsScreen(records = rows, today = day, zone = zone, cachedStats = cached)
            }
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("指数计算规则").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { visible.value = false }
        compose.onNodeWithContentDescription("指数计算规则").assertDoesNotExist()
        compose.runOnIdle { visible.value = true }
        compose.onNodeWithContentDescription("指数计算规则").assertExists()
        org.junit.Assert.assertEquals(1, calls.get())
    }

    @Test fun trendSelectionKeepsOneRowAt360Dp() {
        showTrend(1f)
        fun row() = periods.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }.also {
            it.zipWithNext().forEach { (left, right) ->
                org.junit.Assert.assertEquals(left.top, right.top, 1f)
                org.junit.Assert.assertEquals(left.bottom, right.bottom, 1f)
                org.junit.Assert.assertTrue(left.right < right.left)
            }
        }
        for (index in 1..2) {
            val before = row()
            compose.mainClock.autoAdvance = false
            val during = try {
                compose.onNodeWithText(periods[index]).performClick()
                compose.mainClock.advanceTimeBy(48)
                row()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            val after = row()
            org.junit.Assert.assertTrue(before[index].width < during[index].width)
            org.junit.Assert.assertTrue(during[index].width < after[index].width)
            org.junit.Assert.assertTrue(before[index - 1].width > after[index - 1].width)
            org.junit.Assert.assertTrue(before[index].left > after[index].left)
        }
    }

    @Test fun monthGetsItsOwnRowAt320Dp() {
        showTrend(1f, width = 320)
        for (title in periods) {
            compose.onNodeWithText(title).performClick()
            val (week, month, year) = periods.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
            org.junit.Assert.assertEquals(week.top, month.top, 1f)
            org.junit.Assert.assertTrue(year.top > month.bottom)
            org.junit.Assert.assertEquals(week.left, year.left, 1f)
        }
    }

    @Test fun trendLabelsStaySeparatedAtDoubleFontSize() {
        showTrend(2f)
        val bounds = periods.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
        bounds.zipWithNext().forEach { (first, second) ->
            org.junit.Assert.assertTrue(second.top > first.bottom || second.left > first.right)
        }
        org.junit.Assert.assertTrue(bounds.last().top > bounds.first().bottom)
    }

    @Test fun emptyScreenWithLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                FeilemeTheme(dynamicColor = false) { StatisticsScreen() }
            }
        }
        compose.onNodeWithContentDescription("指数计算规则").performClick()
        compose.onNodeWithText("关闭").performClick()
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("需要两条相邻且时间准确的记录才能计算间隔"))
        list.performScrollToNode(hasText("按日查看"))
        compose.onNodeWithText("按日查看").assertIsNotEnabled()
    }

    @Test fun mixedIntervalsFitOnOneLineAt360Dp() {
        val day = LocalDate.of(2026, 1, 15)
        val end = day.atStartOfDay().toInstant(ZoneOffset.UTC)
        val records = listOf(0L, 60L, 60L + 22 * 60 + 58, 3L * (3 * 24 + 15) * 60).map {
            FeilemeRecord(it, end.minusSeconds(it * 60))
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                FeilemeTheme(dynamicColor = false) {
                    StatisticsScreen(Modifier.width(360.dp), records, day, ZoneOffset.UTC)
                }
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("平均间隔"))
        val mean = compose.onNodeWithText("平均间隔").fetchSemanticsNode().boundsInRoot
        val median = compose.onNodeWithText("中位间隔").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(mean.top, median.top, 1f)
        org.junit.Assert.assertEquals(mean.bottom, median.bottom, 1f)
        for (value in listOf("3 天 15 小时", "22 小时 58 分")) {
            compose.onNodeWithText(value, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                    val results = mutableListOf<TextLayoutResult>()
                    getLayout(results)
                    val layout = results.single()
                    org.junit.Assert.assertEquals(1, layout.lineCount)
                    org.junit.Assert.assertEquals(value.length, layout.getLineEnd(0, visibleEnd = true))
                    org.junit.Assert.assertTrue("$value: ${layout.getLineRight(0)} / ${layout.size.width}",
                        layout.getLineRight(0) <= layout.size.width + 1f)
                    org.junit.Assert.assertTrue(layout.getLineBottom(0) <= layout.size.height + 1f)
                }
        }
    }

    @Test fun largeTextStacksIntervalMetrics() {
        val day = LocalDate.of(2026, 1, 2)
        val records = listOf(0L, 1L).map {
            FeilemeRecord(it, day.minusDays(it).atStartOfDay().toInstant(ZoneOffset.UTC))
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FeilemeTheme(dynamicColor = false) {
                    StatisticsScreen(records = records, today = day, zone = ZoneOffset.UTC)
                }
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("平均间隔"))
        val mean = compose.onNodeWithText("平均间隔").fetchSemanticsNode().boundsInRoot
        val median = compose.onNodeWithText("中位间隔").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(median.top >= mean.bottom)
    }

    @Test fun exploreHistoryTrendsAndAnnualDetails() {
        val day = LocalDate.of(2026, 1, 2)
        val records = listOf(0L, 1L, 4L).map {
            FeilemeRecord(it, day.minusDays(it).atStartOfDay().toInstant(ZoneOffset.UTC))
        }
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                Scaffold { padding ->
                    StatisticsScreen(Modifier.padding(padding), records, day, ZoneOffset.UTC)
                }
            }
        }
        compose.onNodeWithText("一段撸之气").performClick()
        compose.onNodeWithText("8 / 30 EXP").assertIsDisplayed()
        compose.onNodeWithText("累计 38 EXP").assertIsDisplayed()
        val realmDialog = compose.onNode(isDialog()).fetchSemanticsNode().id
        compose.onNodeWithText("经验规则").performClick()
        org.junit.Assert.assertEquals(realmDialog, compose.onNode(isDialog()).fetchSemanticsNode().id)
        compose.onNodeWithText("30 EXP").assertIsDisplayed()
        compose.onNodeWithText("8 EXP").assertIsDisplayed()
        compose.onNodeWithText("关闭").performClick()
        compose.onNodeWithText("累计 38 EXP").assertIsDisplayed()
        org.junit.Assert.assertEquals(realmDialog, compose.onNode(isDialog()).fetchSemanticsNode().id)
        compose.onNodeWithText("关闭").performClick()
        compose.onNodeWithText("打胶指数").performClick()
        compose.onNodeWithText("指数历史").assertIsDisplayed()
        compose.onNodeWithText("关闭").performClick()
        fun tap(text: String) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
            compose.onNodeWithText(text).performScrollTo().performClick()
        }
        tap("近 30 天")
        compose.onNodeWithText("较 2025年11月4日–12月3日 增加 3 次").assertExists()
        compose.onNodeWithText("1月2日　1 次").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("近期状态"))
        compose.onNodeWithText("近 30 天起飞了 3 次，每天最多 1 次。").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("你更常在凌晨起飞，3 次中有 3 次在 00:00–05:59。").performScrollTo().assertIsDisplayed()
        tap("查看全部")
        compose.onNodeWithText("最长间隔").performScrollTo().assertIsDisplayed()
        tap("收起")
        compose.onNodeWithText("最长间隔").assertDoesNotExist()
        tap("时段分布")
        compose.onNodeWithText("00:00–00:59　3 次").assertExists()
        tap("按日查看")
        compose.onNodeWithText("2026-01-02").assertIsDisplayed()
        compose.onNodeWithText("关闭").performClick()
        compose.onNodeWithContentDescription("上一年").performScrollTo().performClick()
        compose.onNodeWithContentDescription("上一年").performClick()
        compose.onNodeWithText("2025 年之前暂无记录").assertDoesNotExist()
        tap("按日查看")
        compose.onNode(hasText("2025-12-29") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithText("2026-01-02").assertDoesNotExist()
        compose.onNodeWithText("关闭").performClick()
        tap("累计概览")
        compose.onNodeWithText("首次记录").assertIsDisplayed()
        tap("累计概览")
        compose.onNodeWithText("首次记录").assertDoesNotExist()
    }
}
