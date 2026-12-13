package io.github.zaza2h.hitgum.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class DaymarkRecord(val id: Long, val time: Instant)

internal class RecordStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "daymark.db", null, 1) {
    private val lock = Mutex()
    private val mutableRecords = MutableStateFlow<List<DaymarkRecord>?>(null)
    val records = mutableRecords.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, time_ms INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No database migration from version $oldVersion to $newVersion")
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        lock.withLock { loadIfNeeded() }
    }

    suspend fun add(time: Instant): DaymarkRecord = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = loadIfNeeded()
            val values = ContentValues().apply { put("time_ms", time.toEpochMilli()) }
            val id = writableDatabase.insertOrThrow("records", null, values)
            val record = DaymarkRecord(id, Instant.ofEpochMilli(time.toEpochMilli()))
            mutableRecords.value = (current + record).sortedBy(DaymarkRecord::time)
            record
        }
    }

    suspend fun remove(id: Long) = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = loadIfNeeded()
            writableDatabase.delete("records", "id = ?", arrayOf(id.toString()))
            mutableRecords.value = current.filterNot { it.id == id }
        }
    }

    private fun loadIfNeeded(): List<DaymarkRecord> {
        mutableRecords.value?.let { return it }
        return readableDatabase.rawQuery("SELECT id, time_ms FROM records ORDER BY time_ms, id", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(DaymarkRecord(cursor.getLong(0), Instant.ofEpochMilli(cursor.getLong(1))))
                    }
                }
            }.also { mutableRecords.value = it }
    }

    companion object {
        private var instance: RecordStore? = null

        @Synchronized
        fun get(context: Context): RecordStore =
            instance ?: RecordStore(context.applicationContext).also { instance = it }
    }
}
