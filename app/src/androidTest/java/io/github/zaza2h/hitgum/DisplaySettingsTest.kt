package io.github.zaza2h.hitgum

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.zaza2h.hitgum.feature.settings.SettingsScreen
import io.github.zaza2h.hitgum.feature.statistics.StatisticsScreen
import io.github.zaza2h.hitgum.ui.theme.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DisplaySettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchDefaultsAndDarkMode() {
        val display = DisplaySettings()
        val dark = mutableStateOf(true)
        var surface = Color.Unspecified
        var accent = Color.Unspecified
        compose.setContent {
            CompositionLocalProvider(LocalDisplaySettings provides display) {
                DaymarkTheme(darkTheme = dark.value, palette = PaletteSettings(), pureBlack = display.pureBlack) {
                    surface = MaterialTheme.colorScheme.surface
                    accent = MaterialTheme.colorScheme.primary
                    SettingsScreen(1, {}, {}, ThemeMode.SYSTEM, {}, true, {}, PaletteSettings(), {})
                }
            }
        }
        val original = compose.runOnIdle { accent }
        compose.onNodeWithText("纯黑背景").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle {
            assertEquals(Color.Black, surface)
            assertEquals(original, accent)
            dark.value = false
        }
        compose.runOnIdle { assertNotEquals(Color.Black, surface) }
        for (title in listOf("显示等级", "显示经验值")) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).assertIsOn().performClick().assertIsOff()
        }
        compose.runOnIdle {
            assertFalse(display.showLevel)
            assertFalse(display.showExperience)
        }
    }

    @Test fun independentStatisticsVisibility() {
        val display = DisplaySettings()
        compose.setContent {
            CompositionLocalProvider(LocalDisplaySettings provides display) {
                DaymarkTheme { StatisticsScreen() }
            }
        }
        val level = compose.onNodeWithText("Lv.", substring = true)
        val xp = compose.onNodeWithText("累计 0 EXP")
        level.assertExists().performClick()
        xp.assertExists()
        compose.onNodeWithText("经验规则").assertExists()
        compose.onNodeWithText("关闭").performClick()
        compose.runOnIdle { display.changeExperience(false) }
        level.assertExists().performClick()
        xp.assertDoesNotExist()
        compose.onNodeWithText("经验规则").assertDoesNotExist()
        compose.onNodeWithText("关闭").performClick()
        compose.runOnIdle { display.changeLevel(false) }
        level.assertDoesNotExist()
        xp.assertDoesNotExist()
        compose.runOnIdle { display.changeExperience(true) }
        xp.assertExists().performClick()
        compose.onNodeWithText("经验规则").assertExists()
        level.assertDoesNotExist()
    }
}
