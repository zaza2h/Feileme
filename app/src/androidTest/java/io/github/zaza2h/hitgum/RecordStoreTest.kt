package io.github.zaza2h.hitgum

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordStore
import io.github.zaza2h.hitgum.data.RecordType
import java.time.Instant
import java.time.ZoneOffset
import io.github.zaza2h.hitgum.data.RecordEdit
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordStoreTest {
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
