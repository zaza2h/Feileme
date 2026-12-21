package com.hitgum.feileme

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.ZhengqiBackup
import com.hitgum.feileme.feature.home.HomeScreen
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.time.ZonedDateTime
import org.junit.Rule
import org.junit.Test

class HomeGapTest {
    @get:Rule val compose = createComposeRule()

    @Test fun importedDatesShowEstimatesUntilNextExactRecord() {
        val now = ZonedDateTime.parse("2026-12-19T22:09:00+08:00")
        val json = """{"version":2,"records":[
            {"calendar":20261123,"zw":1,"yj":0},
            {"calendar":20261216,"zw":1,"yj":0}]}"""
        val rows = mutableStateOf(ZhengqiBackup.read(json.byteInputStream(), now.zone, now.toInstant()))
        compose.setContent {
            FeilemeTheme(dynamicColor = false) {
                HomeScreen(onRecord = {}, records = rows.value, now = now, fillHours = 144)
            }
        }
        compose.onNodeWithText("约 3 天").assertIsDisplayed()
        compose.onNodeWithText("约 23 天").assertIsDisplayed()
        compose.onNodeWithText("约 50%").assertIsDisplayed()
        compose.runOnIdle { rows.value += FeilemeRecord(3, now.minusMinutes(5).toInstant()) }
        compose.onNodeWithText("5 分").assertIsDisplayed()
        compose.onNodeWithText("0%").assertIsDisplayed()
    }
}
