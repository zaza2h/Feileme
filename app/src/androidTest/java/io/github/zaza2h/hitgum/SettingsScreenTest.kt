package io.github.zaza2h.hitgum

import android.content.res.Configuration
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsNotEnabled
import io.github.zaza2h.hitgum.feature.settings.FillTimeDialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.mutableStateOf
import io.github.zaza2h.hitgum.feature.lock.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.feature.settings.SettingsScreen
import io.github.zaza2h.hitgum.ui.components.DaymarkHaptics
import io.github.zaza2h.hitgum.ui.components.Haptic
import io.github.zaza2h.hitgum.ui.components.LocalHaptics
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import io.github.zaza2h.hitgum.feature.settings.LocalTransfer
import io.github.zaza2h.hitgum.feature.settings.TransferActions
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import io.github.zaza2h.hitgum.ui.theme.PaletteSettings
import io.github.zaza2h.hitgum.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fillTimeTicksOnlyOnChangesAndKeepsManualInput() {
        val events = mutableListOf<Haptic>()
        val haptics = DaymarkHaptics(perform = { events.add(it) })
        var saved = 0
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                DaymarkTheme { FillTimeDialog(72, {}) { saved = it } }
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
        val haptics = DaymarkHaptics(persist = { saved.add(it) }, perform = { events.add(it) })
        compose.setContent {
            CompositionLocalProvider(LocalHaptics provides haptics) {
                DaymarkTheme(dynamicColor = false) {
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

    @Test fun importAndExportTriggerSeparateActions() {
        val actions = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalTransfer provides TransferActions(
                open = { actions.add("import") }, export = { actions.add("export") },
                zhengqi = { actions.add("zhengqi") }
            )) {
                DaymarkTheme(dynamicColor = false) {
                    SettingsScreen(
                        fillHours = 1, onFillHoursChange = {}, onOpenAbout = {},
                        themeMode = ThemeMode.SYSTEM, onThemeModeChange = {},
                        predictiveBack = true, onPredictiveBackChange = {},
                        palette = PaletteSettings(), onPaletteChange = {}
                    )
                }
            }
        }
        for (title in listOf("导出记录", "导入记录", "从正气导入")) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("export", "import", "zhengqi"), actions) }
    }

    @Test fun privacyOptionsOnlyChangeAfterConfirmation() {
        val saved = mutableStateOf(LockOptions())
        var pending: LockOptions? = null
        compose.setContent {
            CompositionLocalProvider(LocalLockControls provides LockControls(saved.value) { pending = it }) {
                DaymarkTheme(dynamicColor = false) {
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
    }

    @Test fun paletteSpecAlignsWithPaletteStyleAt360Dp() {
        val palette = PaletteSettings()
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { screenWidthDp = 360 }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalDensity provides Density(LocalDensity.current.density, 1f)
            ) {
                DaymarkTheme(dynamicColor = false) {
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
