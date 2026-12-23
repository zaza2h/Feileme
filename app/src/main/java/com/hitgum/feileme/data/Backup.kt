package com.hitgum.feileme.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.hitgum.feileme.ui.theme.*
import java.io.*
import java.security.MessageDigest

private val flags = setOf("predictive_back", "pure_black", "show_level", "show_experience",
    "haptic_feedback", "dynamic_color")
private val backupKeys = flags + setOf("water_fill_hours", "accent_rgb", "recent_accents",
    "palette_style", "palette_spec", "theme_mode")

private fun parse(key: String, value: String): Any = when (key) {
    in flags -> value.toBooleanStrict()
    "water_fill_hours" -> value.toInt().also { require(it > 0) }
    "accent_rgb" -> value.toInt().also { require(it in -1..0xffffff) }
    "recent_accents" -> value.also {
        if (it.isNotEmpty()) {
            val colors = it.split(',')
            require(colors.size <= 5 && colors.all { color -> color.toInt() in 0..0xffffff })
        }
    }
    "theme_mode" -> value.also { require(ThemeMode.entries.any { mode -> mode.key == value }) }
    "palette_style" -> PaletteStyle.valueOf(value).name
    "palette_spec" -> PaletteSpec.valueOf(value).name
    else -> error("Unknown preference")
}

internal data class Backup(val records: List<FeilemeRecord>, val settings: Map<String, Any>) {
    fun applyTo(prefs: SharedPreferences): Boolean {
        val editor = prefs.edit()
        backupKeys.forEach { editor.remove(it) }
        settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is String -> editor.putString(key, value)
            }
        }
        return editor.commit()
    }

    fun encode(): ByteArray {
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        out.writeUTF("feileme-backup-v1")
        out.writeInt(settings.size)
        settings.forEach { (key, value) ->
            out.writeUTF(key)
            out.writeUTF(value.toString())
        }
        out.writeInt(records.size)
        if (records.isNotEmpty()) RecordCsv.write(records, out)
        out.write(digest(bytes.toByteArray()))
        return bytes.toByteArray()
    }

    companion object {
        private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)

        fun read(input: InputStream): Backup {
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                require(buffer.size() + n <= 14 * 1024 * 1024)
                buffer.write(chunk, 0, n)
            }
            val bytes = buffer.toByteArray()
            val end = bytes.size - 32
            require(end > 0 && digest(bytes.copyOf(end)).contentEquals(bytes.copyOfRange(end, bytes.size)))
            val data = DataInputStream(ByteArrayInputStream(bytes, 0, end))
            require(data.readUTF() == "feileme-backup-v1")
            val settings = buildMap {
                val count = data.readInt()
                require(count in 0..backupKeys.size)
                repeat(count) {
                    val key = data.readUTF()
                    require(put(key, parse(key, data.readUTF())) == null)
                }
            }
            val count = data.readInt()
            val rows = if (count == 0) {
                require(data.available() == 0)
                emptyList()
            } else RecordCsv.read(data)
            require(rows.size == count)
            return Backup(rows, settings)
        }
    }
}

internal val Context.userPreferences get() = getSharedPreferences("feileme_preferences", Context.MODE_PRIVATE)

internal fun SharedPreferences.backupSettings() =
    all.filterKeys { it in backupKeys }.mapValues { requireNotNull(it.value) }

internal suspend fun Context.writeBackup(uri: Uri, store: RecordStore) {
    val snapshot = store.snapshot()
    val bytes = snapshot.encode()
    checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
    val verified = checkNotNull(contentResolver.openInputStream(uri)).use { Backup.read(it) }
    check(verified.settings == snapshot.settings && verified.records == snapshot.records.map { it.copy(id = 0) })
}
