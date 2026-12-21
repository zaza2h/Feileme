package com.hitgum.feileme.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.Instant
import java.time.ZoneId
import android.database.SQLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class RecordType { MASTURBATION, NOCTURNAL_EMISSION }

internal data class RecordEdit(
    val type: RecordType, val time: Instant, val zone: ZoneId, val delta: Int,
    val changes: RecordChange? = null
)

internal data class RecordChange(val added: List<FeilemeRecord>, val removed: List<FeilemeRecord>)

internal class RecordStore constructor(context: Context, databaseName: String) :
    SQLiteOpenHelper(context, databaseName, null, 3) {
    private val lock = Mutex()
    private val mutableRecords = MutableStateFlow<List<FeilemeRecord>?>(null)
    val records = mutableRecords.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, time_ms INTEGER NOT NULL, type TEXT NOT NULL DEFAULT 'MASTURBATION')")
        addTimeColumns(db)
    }

    private fun addTimeColumns(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE records ADD COLUMN precision TEXT NOT NULL DEFAULT 'EXACT'")
        db.execSQL("ALTER TABLE records ADD COLUMN latest_ms INTEGER")
        db.execSQL("ALTER TABLE records ADD COLUMN recorded_zone TEXT")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE records ADD COLUMN type TEXT NOT NULL DEFAULT 'MASTURBATION'")
        }
        if (oldVersion < 3) addTimeColumns(db)
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        lock.withLock { loadIfNeeded() }
    }

    suspend fun merge(incoming: List<FeilemeRecord>, byDayIn: ZoneId? = null): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            val added = missingRecords(loadIfNeeded(), incoming, byDayIn)
            if (added.isNotEmpty()) commit(added, emptyList())
            added.size
        }
    }

    suspend fun edit(edit: RecordEdit): RecordChange = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = loadIfNeeded()
            edit.changes?.let { changes ->
                if (!current.containsAll(changes.removed)) throw SQLException("Record changed")
                return@withLock commit(changes.added, changes.removed)
            }
            val date = edit.time.atZone(edit.zone).toLocalDate()
            val removed = if (edit.delta < 0) current.asReversed().asSequence()
                .filter { it.type == edit.type && it.local(edit.zone).toLocalDate() == date }
                .take(-edit.delta).toList() else emptyList()
            if (removed.size < -edit.delta) throw SQLException("Record count changed")
            val added = List(edit.delta.coerceAtLeast(0)) {
                FeilemeRecord(0, Instant.ofEpochMilli(edit.time.toEpochMilli()), edit.type)
            }
            commit(added, removed)
        }
    }

    suspend fun undo(change: RecordChange) = withContext(Dispatchers.IO) {
        lock.withLock { commit(change.removed, change.added) }
    }

    private fun commit(insert: List<FeilemeRecord>, delete: List<FeilemeRecord>): RecordChange {
        val current = loadIfNeeded()
        val db = writableDatabase
        db.beginTransaction()
        val added = try {
            for (record in delete) {
                if (db.delete("records", "id = ?", arrayOf(record.id.toString())) != 1) {
                    throw SQLException("Record no longer exists")
                }
            }
            val rows = insert.map { record ->
                val values = ContentValues().apply {
                    if (record.id != 0L) put("id", record.id)
                    put("time_ms", record.time.toEpochMilli())
                    put("type", record.type.name)
                    put("precision", record.precision.name)
                    put("latest_ms", record.latestPossible.toEpochMilli())
                    put("recorded_zone", record.recordedZone)
                }
                record.copy(id = db.insertOrThrow("records", null, values))
            }
            db.setTransactionSuccessful()
            rows
        } finally {
            db.endTransaction()
        }
        mutableRecords.value = updatedRecords(current, added, delete)
        return RecordChange(added, delete)
    }

    private fun loadIfNeeded(): List<FeilemeRecord> {
        mutableRecords.value?.let { return it }
        return readableDatabase.rawQuery(
            "SELECT id, time_ms, type, precision, COALESCE(latest_ms,time_ms), recorded_zone FROM records ORDER BY time_ms, id", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(FeilemeRecord(
                            cursor.getLong(0),
                            Instant.ofEpochMilli(cursor.getLong(1)),
                            RecordType.valueOf(cursor.getString(2)),
                            TimePrecision.valueOf(cursor.getString(3)),
                            Instant.ofEpochMilli(cursor.getLong(4)),
                            cursor.getString(5)
                        ))
                    }
                }
            }.also { mutableRecords.value = it }
    }

    companion object {
        private var instance: RecordStore? = null

        @Synchronized
        fun get(context: Context): RecordStore =
            instance ?: RecordStore(context.applicationContext, "feileme.db").also { instance = it }
    }
}

private val recordOrder = compareBy(FeilemeRecord::time, FeilemeRecord::id)

// The database and every published snapshot are already ordered by time and id.
internal fun updatedRecords(
    current: List<FeilemeRecord>,
    added: List<FeilemeRecord>,
    removed: List<FeilemeRecord>
): List<FeilemeRecord> {
    val incoming = added.sortedWith(recordOrder)
    if (removed.isEmpty() && (current.isEmpty() || incoming.isEmpty() ||
            recordOrder.compare(current.last(), incoming.first()) <= 0)) return current + incoming

    val deleted = removed.mapTo(hashSetOf()) { it.id }
    return buildList(current.size + incoming.size) {
        var index = 0
        for (record in current) {
            if (deleted.isNotEmpty() && record.id in deleted) continue
            while (index < incoming.size && recordOrder.compare(incoming[index], record) < 0) {
                add(incoming[index++])
            }
            add(record)
        }
        while (index < incoming.size) add(incoming[index++])
    }
}
