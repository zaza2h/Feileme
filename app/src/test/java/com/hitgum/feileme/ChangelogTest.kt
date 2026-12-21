package com.hitgum.feileme

import com.hitgum.feileme.feature.settings.ReleaseStage
import com.hitgum.feileme.feature.settings.parseChangelog
import org.junit.Assert.assertEquals
import org.junit.Test

class ChangelogTest {
    @Test
    fun groupsNumberedBetasBeforeLegacyAlphaReleases() {
        val groups = parseChangelog("""
            1.0.0 Beta 1
            - 首个测试版
            1.0.0 Beta 10
            - 第十版
            1.0.0 Beta 2
            - 第二版
            Alpha 0.8
            - 旧版
        """.trimIndent())
        assertEquals(listOf(ReleaseStage.Beta, ReleaseStage.Alpha), groups.keys.toList())
        val beta = groups.getValue(ReleaseStage.Beta)
        assertEquals(listOf("1.0.0 Beta 10", "1.0.0 Beta 2", "1.0.0 Beta 1"), beta.map { it.version })
        assertEquals(listOf("首个测试版"), beta.last().changes)
        assertEquals(listOf("旧版"), groups.getValue(ReleaseStage.Alpha).single().changes)
    }

    @Test
    fun sortsStagesAndNumericVersionsWithoutLosingChanges() {
        val groups = parseChangelog("""
            飞了么 更新日志
            Alpha 0.9
            - 第一条
            Beta 1.0
            - 测试
            1.0
            - 正式发布
            Alpha 0.10
            - 开头
            - 结尾
            正式版 1.1
            - 更新
        """.trimIndent())
        assertEquals(listOf(ReleaseStage.Stable, ReleaseStage.Beta, ReleaseStage.Alpha), groups.keys.toList())
        assertEquals("正式版 1.1", groups.getValue(ReleaseStage.Stable).first().version)
        val alpha = groups.getValue(ReleaseStage.Alpha)
        assertEquals(listOf("Alpha 0.10", "Alpha 0.9"), alpha.map { it.version })
        assertEquals(listOf("开头", "结尾"), alpha.first().changes)
        assertEquals(setOf(ReleaseStage.Alpha), parseChangelog("Alpha 0.6\n- 更新").keys)
    }
}
