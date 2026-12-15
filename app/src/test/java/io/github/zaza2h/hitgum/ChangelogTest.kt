package io.github.zaza2h.hitgum

import io.github.zaza2h.hitgum.feature.settings.ReleaseStage
import io.github.zaza2h.hitgum.feature.settings.parseChangelog
import org.junit.Assert.assertEquals
import org.junit.Test

class ChangelogTest {
    @Test
    fun sortsStagesAndNumericVersionsWithoutLosingChanges() {
        val groups = parseChangelog("""
            Daymark 更新日志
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
