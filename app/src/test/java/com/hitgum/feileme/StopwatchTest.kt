package com.hitgum.feileme

import com.hitgum.feileme.data.*
import com.hitgum.feileme.feature.timer.EndPrompt
import com.hitgum.feileme.feature.timer.needsTimerTextUpdates
import com.hitgum.feileme.feature.timer.noticeKey
import com.hitgum.feileme.feature.timer.noticeTitle
import com.hitgum.feileme.feature.timer.noticeBody
import java.time.ZoneOffset
import java.io.ByteArrayOutputStream
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class StopwatchTest {
    private val start = TimerClock(80000, 500, 7)
    private val timer = Stopwatch(start.wall, 0, start)

    @Test fun collapsedTimerTextUpdatesFromAndroid16Onward() {
        for (sdk in 31..35) assertFalse(needsTimerTextUpdates(sdk))
        assertTrue(needsTimerTextUpdates(36))
        assertTrue(needsTimerTextUpdates(37))
    }

    @Test fun pauseExcludesIdleTimeAndWallChanges() {
        val paused = timer.pause(TimerClock(70000, 2050, 7))
        assertEquals(1550L, paused.elapsed(9000))
        val resumed = paused.copy(anchor = TimerClock(110000, 9500, 7))
        val record = resumed.record(TimerClock(115000, 14500, 7))
        assertEquals(6550L, record.durationMs)
        assertEquals(Instant.ofEpochMilli(115000), record.time)
        assertEquals(RecordType.MASTURBATION, record.type)
    }

    @Test fun rebootReanchorsOnceEvenIfNewUptimeIsLonger() {
        val recovered = timer.recover(TimerClock(93000, 3000, 8))
        assertEquals(14000L, recovered.elapsed(4000))
        assertEquals(recovered, recovered.recover(TimerClock(99999, 5000, 8)))
        assertEquals("00:59", timerText(59999))
        assertEquals("01:00", timerText(60000))
        assertEquals("1:00:00", timerText(3600000))
    }

    @Test fun timerUsesCompactPaddedMinutesAndSeconds() {
        assertEquals("00:09", timerText(9000))
        assertEquals("00:16", timerText(16000))
        assertEquals("59:59", timerText(3599999))
    }

    @Test fun runningTitleLeavesTimeToSystemAndPausedTitleKeepsFrozenTime() {
        val zone = ZoneOffset.ofHours(8)
        val paused = timer.copy(anchor = null, accumulated = 332999)
        assertEquals("计时中", timer.noticeTitle(false))
        assertEquals("00:00", timer.noticeTitle(false, timerText(timer.elapsed(start.ticks))))
        assertEquals("05:33", timer.noticeTitle(false, timerText(timer.elapsed(start.ticks + 333000))))
        assertEquals("确认结束计时？", timer.noticeTitle(true, "05:33"))
        assertEquals("已暂停 · 05:32", paused.noticeTitle(false))
        assertEquals("开始于 08:01", timer.noticeBody(false, zone))
        assertEquals(timer.noticeBody(false, zone), paused.noticeBody(false, zone))
        assertEquals("确认结束计时？", timer.noticeTitle(true))
        assertEquals("确认结束计时？ · 1:05:32", paused.copy(accumulated = 3932000).noticeTitle(true))
        assertEquals("5 秒后自动取消", timer.noticeBody(true, zone))
        assertEquals(timer.noticeBody(true, zone), paused.noticeBody(true, zone))
    }

    @Test fun confirmationExpiresAndCannotBeReplayedOnAnotherPrompt() {
        val request = EndPrompt(timer, start.ticks + EndPrompt.TIMEOUT_MS)
        assertTrue(request.accepts(timer, start.ticks + 4999, request.deadline))
        assertFalse(request.accepts(timer, start.ticks + 5000, request.deadline))
        assertFalse(request.copy(deadline = request.deadline + 1000)
            .accepts(timer, start.ticks + 2000, request.deadline))
        assertFalse(request.accepts(null, start.ticks + 1000, request.deadline))
    }

    @Test fun oldButtonsAreInvalidAfterPauseResumeOrRestart() {
        val paused = timer.pause(start.copy(ticks = 1700))
        val resumed = paused.copy(anchor = start.copy(ticks = 3000))
        val restarted = timer.copy(started = start.wall + 1)
        val sessions = listOf(timer, paused, resumed, restarted)
        assertEquals(4, sessions.map { it.noticeKey() }.distinct().size)
        val request = EndPrompt(timer, 5500)
        sessions.drop(1).forEach { assertFalse(request.accepts(it, 3200, 5500)) }
    }

    @Test fun exportPreservesTimedAndUntimedRecords() {
        val records = listOf(FeilemeRecord(0, Instant.EPOCH), timer.record(TimerClock(81500, 2000, 7)))
        val out = ByteArrayOutputStream()
        RecordCsv.write(records, out)
        assertEquals(records, RecordCsv.read(out.toByteArray().inputStream()))
        val backup = Backup(records, emptyMap())
        assertEquals(backup, Backup.read(backup.encode().inputStream()))
    }
}
