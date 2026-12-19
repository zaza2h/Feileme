package io.github.zaza2h.hitgum

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordStore
import io.github.zaza2h.hitgum.data.RecordType
import java.time.Instant
import java.time.ZoneOffset
import io.github.zaza2h.hitgum.data.RecordEdit
import io.github.zaza2h.hitgum.data.RecordChange
import io.github.zaza2h.hitgum.data.TimePrecision
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordStoreTest {
    @Test fun mergePreservesMultiplicityAcrossReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${UUID.randomUUID()}.db"
        val row = DaymarkRecord(0, Instant.EPOCH)
        val rows = listOf(row, row, row.copy(type = RecordType.NOCTURNAL_EMISSION))
        try {
            RecordStore(context, name).use { store ->
                assertEquals(1, store.merge(listOf(row)))
                assertEquals(2, store.merge(rows))
                assertEquals(3, store.records.value!!.size)
            }
            RecordStore(context, name).use { store ->
                assertEquals(0, store.merge(rows))
                assertEquals(rows, store.load().map { it.copy(id = 0) })
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun timeOnlyEditSurvivesReopeningAndUndoRestoresExactRecord() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${UUID.randomUUID()}.db"
        val zone = ZoneOffset.ofHours(8)
        val original = DaymarkRecord(1, Instant.EPOCH)
        val changed = DaymarkRecord.entry(1, original.type, original.local(zone).toLocalDate(),
            zone, Instant.EPOCH, TimePrecision.UNKNOWN)!!
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, time_ms INTEGER NOT NULL, type TEXT NOT NULL)")
                db.execSQL("INSERT INTO records(time_ms, type) VALUES(0, 'MASTURBATION')")
                db.version = 2
            }
            val change = RecordStore(context, name).use { store ->
                assertEquals(original, store.load().single())
                store.edit(RecordEdit(original.type, Instant.EPOCH, zone, 0,
                    RecordChange(listOf(changed), listOf(original))))
            }
            RecordStore(context, name).use { store ->
                assertEquals(changed, store.load().single())
                store.undo(change)
                assertEquals(original, store.load().single())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migrateReloadAndUndoWithoutChangingEarlierEvents() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${UUID.randomUUID()}.db"
        val old = DaymarkRecord(1, Instant.EPOCH)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, time_ms INTEGER NOT NULL)")
                db.execSQL("INSERT INTO records (time_ms) VALUES (0)")
                db.version = 1
            }
            val night = RecordStore(context, name).use { store ->
                assertEquals(listOf(old), store.load())
                store.edit(RecordEdit(RecordType.NOCTURNAL_EMISSION, Instant.ofEpochMilli(1), ZoneOffset.UTC, 1))
            }
            RecordStore(context, name).use { store ->
                assertEquals(listOf(old, night.added.single()), store.load())
                store.undo(night)
                val edit = RecordEdit(RecordType.MASTURBATION, Instant.ofEpochSecond(60), ZoneOffset.UTC, 2)
                val batch = store.edit(edit)
                val other = store.edit(edit.copy(type = RecordType.NOCTURNAL_EMISSION, delta = 1))
                val next = store.edit(edit.copy(time = edit.time.plusSeconds(86400), delta = 1))
                val before = store.load()
                val reduced = store.edit(edit.copy(delta = -2))
                assertEquals(listOf(old) + other.added + next.added, store.load())
                store.undo(reduced)
                assertEquals(before, store.load())
                store.undo(next)
                store.undo(other)
                store.undo(batch)
            }
            RecordStore(context, name).use { assertEquals(listOf(old), it.load()) }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
