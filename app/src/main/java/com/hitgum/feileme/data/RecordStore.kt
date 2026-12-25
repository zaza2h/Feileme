package com.hitgum.feileme.data

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import androidx.core.database.sqlite.transaction
import java.util.UUID
import org.json.JSONArray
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
) {
    // Reusing the request retries it. A copy represents a new user action.
    val operationId = UUID.randomUUID().toString()
}

internal data class RecordChange(val added: List<FeilemeRecord>, val removed: List<FeilemeRecord>)

internal class RecordStore(
    context: Context,
    databaseName: String,
    private val prefs: SharedPreferences = context.userPreferences,
    private val available: () -> Long = { context.filesDir.usableSpace },
    private val checkpoint: (String) -> Unit = {}
) : SQLiteOpenHelper(context, databaseName, null, 5) {
    val controller by lazy { RecordController(this) }
    private val lock = Mutex()
    private val mutableRecords = MutableStateFlow<List<FeilemeRecord>?>(null)
    val records = mutableRecords.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, time_ms INTEGER NOT NULL, type TEXT NOT NULL DEFAULT 'MASTURBATION')")
        addTimeColumns(db)
        createJournal(db)
        addTimer(db)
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
        if (oldVersion < 4) createJournal(db)
        if (oldVersion < 5) addTimer(db)
    }

    private fun addTimer(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE records ADD COLUMN duration_ms INTEGER")
        db.execSQL("""CREATE TABLE stopwatch (id INTEGER PRIMARY KEY CHECK(id=1),
            started INTEGER NOT NULL, accumulated INTEGER NOT NULL, wall INTEGER, ticks INTEGER, boot INTEGER)""")
    }

    private val app = context.applicationContext
    private val active = MutableStateFlow<Stopwatch?>(null)
    val stopwatch = active.asStateFlow()

    private fun readTimer(db: SQLiteDatabase): Stopwatch? =
        db.rawQuery("SELECT started, accumulated, wall, ticks, boot FROM stopwatch", null).use {
            if (!it.moveToFirst()) return null
            val anchor = if (it.isNull(2)) null else TimerClock(it.getLong(2), it.getLong(3), it.getInt(4))
            val saved = Stopwatch(it.getLong(0), it.getLong(1), anchor)
            val recovered = saved.recover(TimerClock.now(app))
            if (saved != recovered) db.writeTimer(recovered)
            recovered
        }

    private fun SQLiteDatabase.writeTimer(timer: Stopwatch?) {
        if (timer == null) delete("stopwatch", null, null)
        else execSQL("INSERT OR REPLACE INTO stopwatch VALUES (1,?,?,?,?,?)",
            arrayOf<Any?>(timer.started, timer.accumulated, timer.anchor?.wall, timer.anchor?.ticks, timer.anchor?.boot))
    }

    suspend fun updateTimer(expected: Stopwatch?, action: TimerAction, now: TimerClock): FeilemeRecord? =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val current = loadIfNeeded()
                // Ignore a second tap delivered from the previous screen state.
                if (active.value != expected) return@withLock null
                when (action) {
                    TimerAction.Start -> check(expected == null)
                    TimerAction.Pause -> check(expected?.running == true)
                    TimerAction.Resume, TimerAction.Discard -> check(expected?.running == false)
                    TimerAction.Finish -> check(expected != null)
                }
                val next = when (action) {
                    TimerAction.Start -> Stopwatch(now.wall, 0, now)
                    TimerAction.Pause -> checkNotNull(expected).pause(now)
                    TimerAction.Resume -> checkNotNull(expected).copy(anchor = now)
                    TimerAction.Finish, TimerAction.Discard -> null
                }
                val db = writableDatabase
                val added = db.transaction {
                    writeTimer(next)
                    if (action == TimerAction.Finish) insertRecord(checkNotNull(expected).record(now)) else null
                }
                if (added != null) mutableRecords.value = updatedRecords(current, listOf(added), emptyList())
                active.value = next
                added
            }
        }

    private fun createJournal(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE submissions (operation TEXT PRIMARY KEY, result TEXT NOT NULL)")
        db.execSQL("CREATE TABLE pending_restore (id INTEGER PRIMARY KEY CHECK(id=1), preferences BLOB)")
    }

    private val failure = MutableStateFlow<ReadFailure?>(null)
    val readFailure = failure.asStateFlow()
    private val revision = MutableStateFlow(0)
    val settingsRevision = revision.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        lock.withLock { readConfirmed() }
    }

    suspend fun snapshot() = withContext(Dispatchers.IO) {
        lock.withLock { Backup(loadIfNeeded(), prefs.backupSettings()) }
    }

    suspend fun restore(backup: Backup, expected: Backup, records: Boolean, settings: Boolean): RestoreOutcome =
        withContext(Dispatchers.IO) {
            lock.withLock {
                require(records || settings)
                loadIfNeeded()
                val local = Backup(readConfirmed(), prefs.backupSettings())
                val missing = missingRecords(local.records, backup.records)
                val added = if (records) missing else emptyList()
                if ((settings && local.settings != expected.settings) ||
                    (records && added != missingRecords(expected.records, backup.records))) {
                    return@withLock RestoreOutcome.Changed(local, missing.size)
                }
                val db = writableDatabase
                val previous = if (settings) Backup(emptyList(), local.settings).encode() else null
                val size = if (records) java.io.File(db.path).length() + added.size * 512L else 0L
                if (available() < 1048576L + 2 * size) return@withLock RestoreOutcome.NoSpace
                val inserted = try {
                    // Commit the safety copy first. SQLite rolls back any unfinished second transaction.
                    db.transaction {
                        execSQL("INSERT INTO pending_restore VALUES(1, ?)", arrayOf<Any?>(previous))
                        if (records) execSQL("CREATE TABLE original_records AS SELECT * FROM records")
                        checkpoint("copy")
                    }
                    db.transaction {
                        val rows = added.map { insertRecord(it.copy(id = 0)) }
                        checkpoint("records")
                        if (settings) {
                            check(backup.applyTo(prefs))
                            checkpoint("settings")
                        }
                        clearJournal()
                        rows
                    }
                } catch (e: Exception) {
                    readConfirmed()
                    return@withLock RestoreOutcome.Failed
                }
                if (settings) revision.value++
                mutableRecords.value = updatedRecords(local.records, inserted, emptyList())
                RestoreOutcome.Done(added.size)
            }
        }

    private fun SQLiteDatabase.clearJournal() {
        execSQL("DROP TABLE IF EXISTS original_records")
        execSQL("DELETE FROM pending_restore")
    }

    private fun recover(db: SQLiteDatabase) {
        val previous = db.rawQuery("SELECT preferences FROM pending_restore", null).use {
            if (!it.moveToFirst()) return
            if (it.isNull(0)) null else it.getBlob(0)
        }
        failure.value = ReadFailure.Recovery
        checkpoint("rollback")
        if (previous != null) {
            check(Backup.read(previous.inputStream()).applyTo(prefs))
            revision.value++
        }
        // The marker and record writes can never both commit. The old rows are still live.
        db.transaction { clearJournal() }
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
            replay(edit.operationId)?.let { return@withLock it }
            edit.changes?.let { changes ->
                if (!current.containsAll(changes.removed)) throw SQLException("Record changed")
                return@withLock commit(changes.added, changes.removed, edit.operationId)
            }
            val date = edit.time.atZone(edit.zone).toLocalDate()
            val removed = if (edit.delta < 0) current.asReversed().asSequence()
                .filter { it.type == edit.type && it.local(edit.zone).toLocalDate() == date }
                .take(-edit.delta).toList() else emptyList()
            if (removed.size < -edit.delta) throw SQLException("Record count changed")
            val added = List(edit.delta.coerceAtLeast(0)) {
                FeilemeRecord(0, Instant.ofEpochMilli(edit.time.toEpochMilli()), edit.type)
            }
            commit(added, removed, edit.operationId)
        }
    }

    private fun commit(insert: List<FeilemeRecord>, delete: List<FeilemeRecord>, operation: String? = null): RecordChange {
        val current = loadIfNeeded()
        val db = writableDatabase
        db.beginTransaction()
        val added = try {
            for (record in delete) {
                if (db.delete("records", "id = ?", arrayOf(record.id.toString())) != 1) {
                    throw SQLException("Record no longer exists")
                }
            }
            val rows = insert.map { db.insertRecord(it) }
            if (operation != null) {
                db.execSQL("INSERT INTO submissions VALUES(?,?)",
                    arrayOf(operation, encodeChange(rows, delete)))
            }
            db.setTransactionSuccessful()
            rows
        } finally {
            db.endTransaction()
        }
        mutableRecords.value = updatedRecords(current, added, delete)
        if (operation != null) checkpoint("committed")
        return RecordChange(added, delete)
    }

    private fun SQLiteDatabase.insertRecord(record: FeilemeRecord): FeilemeRecord {
        val values = ContentValues().apply {
            if (record.id != 0L) put("id", record.id)
            put("time_ms", record.time.toEpochMilli())
            put("type", record.type.name)
            put("precision", record.precision.name)
            put("latest_ms", record.latestPossible.toEpochMilli())
            put("recorded_zone", record.recordedZone)
            put("duration_ms", record.durationMs)
        }
        return record.copy(id = insertOrThrow("records", null, values))
    }

    private fun replay(operation: String): RecordChange? =
        readableDatabase.rawQuery("SELECT result FROM submissions WHERE operation=?", arrayOf(operation)).use {
            if (it.moveToFirst()) decodeChange(it.getString(0)) else null
        }

    private fun loadIfNeeded(): List<FeilemeRecord> {
        check(failure.value == null) { "Read confirmation required" }
        mutableRecords.value?.let { return it }
        return readConfirmed()
    }

    private fun readConfirmed(): List<FeilemeRecord> = try {
        recover(writableDatabase)
        checkpoint("read")
        active.value = readTimer(writableDatabase)
        readableDatabase.rawQuery(
            "SELECT id, time_ms, type, precision, COALESCE(latest_ms,time_ms), recorded_zone, duration_ms FROM records ORDER BY time_ms, id", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(FeilemeRecord(
                            cursor.getLong(0),
                            Instant.ofEpochMilli(cursor.getLong(1)),
                            RecordType.valueOf(cursor.getString(2)),
                            TimePrecision.valueOf(cursor.getString(3)),
                            Instant.ofEpochMilli(cursor.getLong(4)),
                            cursor.getString(5),
                            if (cursor.isNull(6)) null else cursor.getLong(6)
                        ))
                    }
                }
            }.also {
                mutableRecords.value = it
                failure.value = null
            }
    } catch (e: Exception) {
        if (failure.value == null) failure.value = ReadFailure.Read
        throw e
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

internal enum class ReadFailure { Read, Recovery }

internal sealed interface RestoreOutcome {
    data class Changed(val local: Backup, val count: Int) : RestoreOutcome
    data class Done(val count: Int) : RestoreOutcome
    data object NoSpace : RestoreOutcome
    data object Failed : RestoreOutcome
}

private fun encodeChange(added: List<FeilemeRecord>, removed: List<FeilemeRecord>): String {
    fun rows(records: List<FeilemeRecord>) = JSONArray().apply {
        records.forEach {
            put(JSONArray().put(it.id).put(it.time.toEpochMilli()).put(it.type.name)
                .put(it.precision.name).put(it.latestPossible.toEpochMilli()).put(it.recordedZone.orEmpty()).put(it.durationMs))
        }
    }
    return JSONArray().put(rows(added)).put(rows(removed)).toString()
}

private fun decodeChange(value: String): RecordChange {
    val change = JSONArray(value)
    fun rows(array: JSONArray) = List(array.length()) { index ->
        val row = array.getJSONArray(index)
        FeilemeRecord(row.getLong(0), Instant.ofEpochMilli(row.getLong(1)),
            RecordType.valueOf(row.getString(2)), TimePrecision.valueOf(row.getString(3)),
            Instant.ofEpochMilli(row.getLong(4)), row.getString(5).ifEmpty { null },
            if (row.isNull(6)) null else row.getLong(6))
    }
    return RecordChange(rows(change.getJSONArray(0)), rows(change.getJSONArray(1)))
}
