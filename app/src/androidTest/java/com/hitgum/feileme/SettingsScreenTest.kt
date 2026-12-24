package com.hitgum.feileme

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import com.hitgum.feileme.feature.settings.SettingsRow
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsNotEnabled
import com.hitgum.feileme.feature.settings.FillTimeDialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import com.hitgum.feileme.feature.settings.RetentionControl
import com.hitgum.feileme.feature.lock.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.feature.settings.SettingsScreen
import com.hitgum.feileme.feature.settings.AboutScreen
import com.hitgum.feileme.feature.settings.DataManagementScreen
import com.hitgum.feileme.ui.components.FeilemeHaptics
import com.hitgum.feileme.ui.components.Haptic
import com.hitgum.feileme.ui.components.LocalHaptics
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import com.hitgum.feileme.feature.settings.LocalTransfer
import com.hitgum.feileme.feature.settings.TransferActions
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.ui.theme.PaletteSettings
import com.hitgum.feileme.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fillTimeTicksOnlyOnChangesAndKeepsManualInput() {
        val events = mutableListOf<Haptic>()
        val haptics = FeilemeHaptics(perform = { events.add(it) })
        var saved = 0
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                FeilemeTheme { FillTimeDialog(72, {}) { saved = it } }
            }
        }
        val plus = compose.onNodeWithContentDescription("增加一小时")
        val minus = compose.onNodeWithContentDescription("减少一小时")
        plus.performClick()
        minus.performClick()
        compose.onNodeWithText("24 小时").performClick().performClick()
        val field = compose.onNodeWithContentDescription("时长（小时）")
        field.performClick().performTextReplacement("1")
        minus.assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(List(3) { Haptic.Tick }, events)
            haptics.change(false)
        }
        plus.performClick()
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle {
            assertEquals(2, saved)
            assertEquals(3, events.size)
        }
    }

    @Test fun hapticsSwitchGatesFeedbackAndPersistsChanges() {
        val saved = mutableListOf<Boolean>()
        val events = mutableListOf<Haptic>()
        val haptics = FeilemeHaptics(persist = { saved.add(it) }, perform = { events.add(it) })
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                FeilemeTheme(dynamicColor = false) {
                    SettingsScreen(
                        fillHours = 1, onFillHoursChange = {}, onOpenAbout = {},
                        themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
                        predictiveBack = true, onPredictiveBackChange = {},
                        palette = PaletteSettings(), onPaletteChange = {}
                    )
                }
            }
        }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("触感反馈"))
        val toggle = compose.onNodeWithText("触感反馈")
        toggle.assertIsOn().performClick().assertIsOff()
        compose.runOnIdle {
            haptics.record()
            haptics.confirm()
            haptics.failure()
            assertTrue(events.isEmpty())
        }
        toggle.performClick().assertIsOn()
        list.performScrollToNode(hasText("主题"))
        compose.onNodeWithText("主题").performClick()
        compose.onNodeWithText("深色").performClick()
        compose.runOnIdle {
            assertEquals(listOf(false, true), saved)
            assertEquals(listOf(Haptic.Tick, Haptic.Tick), events)
        }
    }

    @Test fun rocketLaunchRequiresSevenConsecutiveTapsAndResets() {
        val events = mutableListOf<Haptic>()
        val haptics = FeilemeHaptics(perform = { events.add(it) })
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                FeilemeTheme(dynamicColor = false) { AboutScreen({}, {}) }
            }
        }
        val logo = compose.onNodeWithContentDescription("飞了么图标")
        val success = compose.onNodeWithText("起飞成功！")
        val clock = compose.mainClock
        clock.autoAdvance = false
        try {
            logo.performClick()
            clock.advanceTimeBy(1100)
            repeat(6) { logo.performClick() }
            clock.advanceTimeBy(80)
            success.assertDoesNotExist()
            logo.performClick()
            clock.advanceTimeBy(400)
            success.assertIsDisplayed()
            logo.assertIsNotEnabled()
            clock.advanceTimeBy(1800)
            success.assertDoesNotExist()
            assertEquals(List(7) { Haptic.Tick } + Haptic.Confirm, events)
        } finally {
            clock.autoAdvance = true
        }
    }

    @Test fun aboutShowsPrivacyAndLicensesSeparately() {
        var opened = false
        val links = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) { links.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                FeilemeTheme(dynamicColor = false) {
                    AboutScreen(onBack = {}, onOpenChangelog = { opened = true })
                }
            }
        }
        fun open(label: String) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label))
            compose.onNodeWithText(label).performClick()
        }
        open("隐私说明")
        compose.onNodeWithText("本地存储").assertIsDisplayed()
        compose.onNodeWithText("应用锁").assertExists()
        compose.onNodeWithText("关闭").performClick()
        open("开源许可")
        fun dialogId() = compose.onNode(isDialog()).fetchSemanticsNode().id
        val licenseWindow = dialogId()
        compose.onNodeWithText("GPL-3.0-only").performScrollTo().performClick()
        compose.onNodeWithText("品牌声明").assertExists()
        assertEquals(licenseWindow, dialogId())
        compose.onNodeWithText("GNU GENERAL PUBLIC LICENSE", substring = true).assertDoesNotExist()
        compose.onNodeWithText("查看完整协议").performClick()
        assertEquals(licenseWindow, dialogId())
        compose.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog())).performScrollToNode(
            hasText("GNU GENERAL PUBLIC LICENSE", substring = true)
        )
        compose.onNodeWithText("返回").performClick()
        compose.onNodeWithText("项目开源协议").assertIsDisplayed()
        assertEquals(licenseWindow, dialogId())
        compose.onNodeWithText("返回").performClick()
        assertEquals(licenseWindow, dialogId())
        compose.runOnIdle { assertTrue(links.isEmpty()) }
        compose.onNodeWithText("Apache License 2.0").performScrollTo().performClick()
        compose.onNodeWithText("MaterialKolor").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf("https://www.apache.org/licenses/LICENSE-2.0",
                "https://github.com/jordond/materialkolor/blob/master/LICENSE"), links)
        }
        compose.onNodeWithText("关闭").performClick()
        open("GitHub 项目主页")
        compose.runOnIdle { assertEquals("https://github.com/zaza2h/Feileme", links.last()) }
        open("下载最新版本")
        compose.runOnIdle { assertEquals("https://github.com/zaza2h/Feileme/releases", links.last()) }
        open("更新日志")
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun retentionStepsRespectLimitsAndHaptics() {
        val count = mutableIntStateOf(2)
        val events = mutableListOf<Haptic>()
        val haptics = FeilemeHaptics(perform = { events.add(it) })
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                FeilemeTheme(dynamicColor = false) { RetentionControl(count) }
            }
        }
        val minus = compose.onNodeWithContentDescription("减少保留份数")
        val plus = compose.onNodeWithContentDescription("增加保留份数")
        minus.performClick()
        minus.assertIsNotEnabled()
        compose.onNodeWithContentDescription("1 份").assertIsDisplayed()
        compose.runOnIdle { count.intValue = 29 }
        plus.performClick()
        plus.assertIsNotEnabled()
        compose.onNodeWithContentDescription("30 份").assertIsDisplayed()
        compose.runOnIdle { haptics.change(false) }
        minus.performClick()
        compose.runOnIdle {
            assertEquals(29, count.intValue)
            assertEquals(listOf(Haptic.Tick, Haptic.Tick), events)
        }
    }

    @Test fun dataManagementRoutesAllSixActions() {
        val actions = mutableListOf<String>()
        val showData = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalTransfer provides TransferActions(
                open = { actions.add("import") }, export = { actions.add("export") },
                zhengqi = { actions.add("zhengqi") },
                backup = { actions.add("backup") },
                autoBackup = { actions.add("auto") },
                restore = { actions.add("restore") }
            )) {
                FeilemeTheme(dynamicColor = false) {
                    if (showData.value) DataManagementScreen(onBack = { showData.value = false })
                    else SettingsScreen(
                        onOpenData = { showData.value = true },
                        fillHours = 1, onFillHoursChange = {}, onOpenAbout = {},
                        themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
                        predictiveBack = true, onPredictiveBackChange = {},
                        palette = PaletteSettings(), onPaletteChange = {}
                    )
                }
            }
        }
        for (title in listOf("数据管理", "立即备份", "自动备份", "恢复备份", "导出 CSV", "导入 CSV", "从正气导入")) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("backup", "auto", "restore", "export", "import", "zhengqi"), actions) }
    }

    @Test fun privacyOptionsOnlyChangeAfterConfirmation() {
        val saved = mutableStateOf(LockOptions())
        var pending: LockOptions? = null
        compose.setContent {
            CompositionLocalProvider(LocalLockControls provides LockControls(saved.value) { pending = it }) {
                FeilemeTheme(dynamicColor = false) {
                    SettingsScreen(
                        fillHours = 1, onFillHoursChange = {}, onOpenAbout = {},
                        themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
                        predictiveBack = true, onPredictiveBackChange = {},
                        palette = PaletteSettings(), onPaletteChange = {}, modifier = Modifier.width(360.dp)
                    )
                }
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("应用锁"))
        compose.onNodeWithText("应用锁").performClick()
        compose.onNodeWithText("解锁方式").assertDoesNotExist()
        compose.runOnIdle { saved.value = checkNotNull(pending) }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("解锁方式"))
        compose.onNodeWithText("解锁方式").performClick()
        compose.onNodeWithText("仅锁屏密码").performClick()
        compose.runOnIdle {
            assertEquals(UnlockMethod.CREDENTIAL, pending?.method)
            saved.value = checkNotNull(pending)
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("自动锁定"))
        compose.onNodeWithText("自动锁定").performClick()
        compose.onNodeWithText("5 分钟后").performClick()
        compose.runOnIdle { assertEquals(LockDelay.FIVE_MINUTES, pending?.delay) }
        compose.onNodeWithText("立即").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("数据管理"))
        val lockBottom = compose.onNodeWithText("自动锁定").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(compose.onNodeWithText("数据管理").fetchSemanticsNode().boundsInRoot.top >= lockBottom)
    }

    @Test fun valuePlacementTracksAvailableWidthAndFontScale() {
        val width = mutableIntStateOf(320)
        val scale = mutableStateOf(1.3f)
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { screenWidthDp = 320 }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalDensity provides Density(LocalDensity.current.density, scale.value)
            ) {
                FeilemeTheme(dynamicColor = false) {
                    Box(Modifier.width(width.intValue.dp)) {
                        SettingsRow("主题", icon = { Box(Modifier.size(24.dp)) },
                            summary = "选择应用主题", value = "跟随系统")
                    }
                }
            }
        }
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        fun checkInline() = assertTrue(bounds("跟随系统").left > bounds("主题").right)
        fun style(text: String) = mutableListOf<TextLayoutResult>().also { results ->
            compose.onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        }.single().layoutInput.style
        fun checkStacked() {
            assertTrue(bounds("跟随系统").top >= bounds("主题").bottom)
            assertTrue(bounds("选择应用主题").top >= bounds("跟随系统").bottom)
            assertTrue(style("跟随系统").color != style("选择应用主题").color)
        }
        checkInline()
        val inline = style("跟随系统")
        compose.runOnIdle { width.intValue = 200 }
        checkStacked()
        val stacked = style("跟随系统")
        assertEquals(inline.color, stacked.color)
        assertEquals(inline.fontSize, stacked.fontSize)
        assertEquals(inline.fontWeight, stacked.fontWeight)
        compose.runOnIdle { width.intValue = 320 }
        checkInline()
        compose.runOnIdle { scale.value = 2f }
        checkStacked()
    }

    @Test fun paletteSpecAlignsWithPaletteStyleAt360Dp() {
        val palette = PaletteSettings()
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { screenWidthDp = 360 }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalDensity provides Density(LocalDensity.current.density, 1f)
            ) {
                FeilemeTheme(dynamicColor = false) {
                    SettingsScreen(
                        fillHours = 1, onFillHoursChange = {}, onOpenAbout = {},
                        themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
                        predictiveBack = true, onPredictiveBackChange = {},
                        palette = palette, onPaletteChange = {}, modifier = Modifier.width(360.dp)
                    )
                }
            }
        }
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val style = bounds(palette.style.title)
        val spec = bounds(palette.effectiveSpec.title)
        assertEquals(style.right, spec.right, 1f)
        assertEquals(style.height, spec.height, 1f)
        assertTrue(spec.left > bounds("色彩规范").right)
        assertEquals(bounds("柔和均衡，保留主色调").height, bounds("Material 3 配色版本").height, 1f)
    }
}
