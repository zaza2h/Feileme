package com.hitgum.feileme

import com.hitgum.feileme.feature.settings.backupResultText
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupResultTextTest {
    @Test fun previousAndCurrentResultsShowTheSameTime() {
        for (separator in listOf(" \u00b7 ", "\n")) {
            assertEquals(
                "备份成功" to "2026-12-22 15:31:18",
                backupResultText("备份成功${separator}2026-12-22 15-31-18")
            )
        }
    }

    @Test fun pendingAndFailedResultsStayDistinct() {
        assertEquals("等待首次备份" to null, backupResultText(null))
        assertEquals("备份失败" to "2026-12-22 08:03:04", backupResultText("备份失败\n2026-12-22 08-03-04"))
    }
}
