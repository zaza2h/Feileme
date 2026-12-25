package com.hitgum.feileme

import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.*
import com.hitgum.feileme.feature.lock.*
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class RecoveryTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = UUID.randomUUID().toString()
    private val prefs = app.getSharedPreferences(name, 0)
    private val row = FeilemeRecord(0, Instant.EPOCH)
    private val incoming = Backup(listOf(row, row), mapOf("pure_black" to true))
    private var fail = ""
    private var space = Long.MAX_VALUE
    private fun open() = RecordStore(app, name, prefs, { space }) {
        if (it == fail) error("injected failure")
        if (it == "settings" && fail == "interrupt") throw InterruptedProcess()
    }
    private class InterruptedProcess : Error()

    @After fun close() {
        app.deleteDatabase(name)
        app.deleteSharedPreferences(name)
    }

    @Test fun timerSurvivesReopeningAndFinishesOnlyOnce() = runBlocking {
        val now = TimerClock.now(app)
        val start = now.copy(wall = now.wall - 5000, ticks = now.ticks - 5000)
        open().use { store ->
            store.load()
            store.updateTimer(null, TimerAction.Start, start)
            store.updateTimer(store.stopwatch.value, TimerAction.Pause, start.copy(ticks = start.ticks + 1000))
        }
        open().use { store ->
            store.load()
            assertEquals(1000L, store.stopwatch.value!!.accumulated)
            store.updateTimer(store.stopwatch.value, TimerAction.Resume, now.copy(ticks = now.ticks - 500))
        }
        open().use { store ->
            store.load()
            val timer = store.stopwatch.value!!
            assertTrue(timer.running)
            store.updateTimer(timer, TimerAction.Finish, now)
            assertNull(store.updateTimer(timer, TimerAction.Finish, now))
        }
        open().use { store ->
            val saved = store.load().single()
            assertNull(store.stopwatch.value)
            assertEquals(1500L, saved.durationMs)
            assertEquals(Instant.ofEpochMilli(now.wall), saved.time)
            store.updateTimer(null, TimerAction.Start, now)
            store.updateTimer(store.stopwatch.value, TimerAction.Pause, now)
            store.updateTimer(store.stopwatch.value, TimerAction.Discard, now)
            assertEquals(listOf(saved), store.load())
        }
    }

    @Test fun lateAuthenticationCannotUnlockRecreatedScreen() {
        val session = LockSession()
        val old = AuthenticationRequest()
        val pending = old.begin()
        old.cancel()
        val recreated = AuthenticationRequest()
        val next = recreated.begin()
        assertTrue(pending.isCanceled)
        if (old.complete(pending)) session.authenticated()
        assertFalse(session.unlocked)
        assertTrue(recreated.active)
        if (recreated.complete(next)) session.authenticated()
        assertTrue(session.unlocked)
        assertFalse(recreated.complete(next))
    }

    @Test fun readsDistinguishMissingEmptyAndStale() = runBlocking {
        open().use { store ->
            fail = "read"
            assertTrue(runCatching { store.load() }.isFailure)
            assertNull(store.records.value)
            assertEquals(ReadFailure.Read, store.readFailure.value)
            fail = ""
            assertTrue(store.refresh().isEmpty())
            store.merge(listOf(row))
            val old = store.load()
            fail = "read"
            assertTrue(runCatching { store.refresh() }.isFailure)
            assertEquals(old, store.records.value)
            assertTrue(runCatching { store.merge(incoming.records) }.isFailure)
            fail = ""
            assertEquals(old, store.refresh())
            assertNull(store.readFailure.value)
        }
    }

    @Test fun duplicateDeliveryAndReopenReturnSameBatch() = runBlocking {
        val edit = RecordEdit(row.type, row.time, ZoneOffset.UTC, 3)
        val saved = open().use { store ->
            val results = List(4) { async { store.edit(edit) } }.awaitAll()
            assertEquals(1, results.distinct().size)
            results.first()
        }
        open().use { store ->
            val replay = store.edit(edit)
            assertEquals(saved, replay)
            val second = store.edit(edit.copy())
            assertEquals(saved.added + second.added, store.load())
            val deletion = edit.copy(delta = -1, changes = RecordChange(emptyList(), listOf(saved.added[1])))
            val deleted = store.edit(deletion)
            assertEquals(deleted, store.edit(deletion))
            assertEquals(saved, store.edit(edit))
            assertEquals(saved.added - saved.added[1] + second.added, store.refresh())
        }
    }

    @Test fun upgradeFromBetaTwoAndImportLegacyCsvTwice() = runBlocking {
        app.openOrCreateDatabase(name, 0, null).use { db ->
            db.execSQL("""CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT,
                time_ms INTEGER NOT NULL, type TEXT NOT NULL DEFAULT 'MASTURBATION',
                precision TEXT NOT NULL DEFAULT 'EXACT', latest_ms INTEGER, recorded_zone TEXT)""")
            db.execSQL("INSERT INTO records(time_ms) VALUES(0)")
            db.version = 3
        }
        val csv = """daymark_v1_type,time_utc,precision,latest_utc,recorded_zone
            |MASTURBATION,1970-01-01T00:00:00Z,EXACT,1970-01-01T00:00:00Z,
            |MASTURBATION,1970-01-01T00:00:00Z,EXACT,1970-01-01T00:00:00Z,
        """.trimMargin()
        open().use { store ->
            assertEquals(listOf(row.copy(id = 1)), store.load())
            repeat(2) { pass ->
                assertEquals(1 - pass, store.merge(RecordCsv.read(csv.byteInputStream())))
            }
            val edit = RecordEdit(row.type, row.time, ZoneOffset.UTC, 1)
            store.edit(edit)
            store.edit(edit)
            assertEquals(3, store.load().size)
        }
    }

    @Test fun lostAcknowledgementRetriesTheOriginalOperation() = runBlocking {
        val edit = RecordEdit(row.type, row.time, ZoneOffset.UTC, 2)
        open().use { store ->
            fail = "committed"
            assertTrue(runCatching { store.edit(edit) }.isFailure)
        }
        fail = ""
        open().use { store ->
            val replay = store.edit(edit)
            assertEquals(2, replay.added.size)
            assertEquals(replay.added, store.load())
            assertEquals(replay, store.edit(edit))
            assertEquals(replay.added, store.refresh())
        }
    }

    @Test fun deniedFolderAndCancelledWritePreserveHistory() = runBlocking {
        val folder = "content://test/tree/backup"
        val fresh = android.net.Uri.parse("content://test/new")
        prefs.edit().putString("tree", folder).putString(folder, "old").commit()
        val denied = runCatching {
            app.runBackup(prefs, create = { throw SecurityException() })
        }
        assertTrue(denied.exceptionOrNull() is SecurityException)
        val deleted = mutableListOf<android.net.Uri>()
        val cancelled = runCatching {
            app.runBackup(prefs, { fresh }, deleted::add) { throw CancellationException() }
        }
        assertTrue(cancelled.exceptionOrNull() is CancellationException)
        assertEquals(listOf(fresh), deleted)
        assertEquals("old", prefs.getString(folder, null))
    }

    @Test fun previewSelectionAndSpace() = runBlocking {
        prefs.edit().putBoolean("lock_enabled", true).commit()
        open().use { store ->
            val before = store.snapshot()
            store.merge(listOf(row))
            val changed = store.restore(incoming, before, true, true) as RestoreOutcome.Changed
            assertEquals(1, changed.count)
            space = 0
            assertEquals(RestoreOutcome.NoSpace, store.restore(incoming, changed.local, true, true))
            assertEquals(changed.local, store.snapshot())
            space = Long.MAX_VALUE
            assertEquals(RestoreOutcome.Done(1), store.restore(incoming, changed.local, true, false))
            assertFalse(prefs.contains("pure_black"))
            val rows = store.load()
            assertEquals(RestoreOutcome.Done(0), store.restore(incoming, store.snapshot(), false, true))
            assertEquals(rows, store.load())
            assertTrue(prefs.getBoolean("pure_black", false))
            assertTrue(prefs.getBoolean("lock_enabled", false))
            assertEquals(RestoreOutcome.Done(0), store.restore(incoming, store.snapshot(), true, true))
        }
    }

    @Test fun interruptedRestoreAndRollbackRetry() = runBlocking {
        prefs.edit().putBoolean("pure_black", false).commit()
        val original = open().use { store ->
            store.merge(listOf(row))
            val before = store.snapshot()
            for (stage in listOf("copy", "records", "settings")) {
                fail = stage
                assertEquals(RestoreOutcome.Failed, store.restore(incoming, before, true, true))
                assertEquals(before, store.snapshot())
            }
            fail = "interrupt"
            assertTrue(runCatching { store.restore(incoming, before, true, true) }
                .exceptionOrNull() is InterruptedProcess)
            before
        }
        fail = "rollback"
        open().use { store ->
            assertTrue(runCatching { store.load() }.isFailure)
            assertEquals(ReadFailure.Recovery, store.readFailure.value)
            assertTrue(runCatching { store.merge(incoming.records) }.isFailure)
            fail = ""
            store.refresh()
            assertEquals(original, store.snapshot())
        }
    }
}
