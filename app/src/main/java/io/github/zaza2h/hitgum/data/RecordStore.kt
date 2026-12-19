package io.github.zaza2h.hitgum.data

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

internal data class RecordChange(val added: List<DaymarkRecord>, val removed: List<DaymarkRecord>)

internal class RecordStore constructor(context: Context, databaseName: String) :
    SQLiteOpenHelper(context, databaseName, null, 3) {
    private val lock = Mutex()
    private val mutableRecords = MutableStateFlow<List<DaymarkRecord>?>(null)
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

    suspend fun merge(incoming: List<DaymarkRecord>, byDayIn: ZoneId? = null): Int = withContext(Dispatchers.IO) {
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
                DaymarkRecord(0, Instant.ofEpochMilli(edit.time.toEpochMilli()), edit.type)
            }
            commit(added, removed)
        }
    }

    suspend fun undo(change: RecordChange) = withContext(Dispatchers.IO) {
        lock.withLock { commit(change.removed, change.added) }
    }

    private fun commit(insert: List<DaymarkRecord>, delete: List<DaymarkRecord>): RecordChange {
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
        val ids = delete.mapTo(mutableSetOf()) { it.id }
        mutableRecords.value = (current.filterNot { it.id in ids } + added)
            .sortedWith(compareBy(DaymarkRecord::time, DaymarkRecord::id))
        return RecordChange(added, delete)
    }

    private fun loadIfNeeded(): List<DaymarkRecord> {
        mutableRecords.value?.let { return it }
        return readableDatabase.rawQuery(
            "SELECT id, time_ms, type, precision, COALESCE(latest_ms,time_ms), recorded_zone FROM records ORDER BY time_ms, id", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(DaymarkRecord(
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
            instance ?: RecordStore(context.applicationContext, "daymark.db").also { instance = it }
    }
}
