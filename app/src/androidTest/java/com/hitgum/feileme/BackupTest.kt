package com.hitgum.feileme

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.*
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    @Test fun manualBackupAndInterruptedRestore() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val name = UUID.randomUUID().toString()
        val prefs = app.getSharedPreferences(name, 0)
        val file = File.createTempFile("test", ".flm", app.cacheDir)
        val row = FeilemeRecord(0, Instant.parse("2024-02-01T02:03:04Z"))
        try {
            RecordStore(app, name).use { store ->
                store.merge(listOf(row, row))
                app.writeBackup(Uri.fromFile(file), store)
                RecordStore(app, "$name-empty").use { empty ->
                    val exported = file.inputStream().use { Backup.read(it) }
                    assertEquals(2, empty.merge(exported.records))
                    assertEquals(0, empty.merge(exported.records))
                }
                val bytes = file.readBytes()
                val snapshot = Backup.read(bytes.inputStream())
                assertEquals(listOf(row, row), snapshot.records)
                for (invalid in listOf(bytes.copyOf(bytes.size / 2), bytes.clone().apply { this[9]++ })) {
                    assertTrue(runCatching { Backup.read(invalid.inputStream()) }.isFailure)
                }
                prefs.edit().putBoolean("lock_enabled", true).commit()
                val settings = mapOf("water_fill_hours" to 48, "theme_mode" to "dark", "pure_black" to true)
                val restored = Backup.read(Backup(emptyList(), settings).encode().inputStream())
                assertTrue(restored.applyTo(prefs))
                assertEquals(settings + ("lock_enabled" to true), prefs.all)
                val newRow = row.copy(time = row.time.plusSeconds(1), latestPossible = row.time.plusSeconds(1))
                store.writableDatabase.execSQL("CREATE TRIGGER interrupt BEFORE INSERT ON records WHEN (SELECT count(*) FROM records) = 3 BEGIN SELECT RAISE(ABORT, 'test'); END")
                assertTrue(runCatching { store.merge(listOf(newRow, newRow)) }.isFailure)
            }
            RecordStore(app, name).use { store ->
                assertEquals(listOf(row, row), store.load().map { it.copy(id = 0) })
                store.writableDatabase.execSQL("DROP TRIGGER interrupt")
                val snapshot = file.inputStream().use { Backup.read(it) }
                assertEquals(0, store.merge(snapshot.records))
            }
        } finally {
            file.delete()
            app.deleteSharedPreferences(name)
            app.deleteDatabase(name)
            app.deleteDatabase("$name-empty")
        }
        Unit
    }
}
