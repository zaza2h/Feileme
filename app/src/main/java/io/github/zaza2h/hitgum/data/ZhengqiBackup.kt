package io.github.zaza2h.hitgum.data

import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal object ZhengqiBackup {
    fun read(input: InputStream, zone: ZoneId, now: Instant = Instant.now()): List<DaymarkRecord> {
        val reader = input.bufferedReader()
        val buffer = CharArray(4096)
        val text = buildString {
            while (true) {
                val n = reader.read(buffer)
                if (n < 0) break
                require(length + n <= 4 * 1024 * 1024)
                append(buffer, 0, n)
            }
        }
        val rows = mutableListOf<DaymarkRecord>()
        JsonReader(text.removePrefix("\uFEFF").reader()).use { json ->
            val keys = mutableSetOf<String>()
            json.beginObject()
            while (json.hasNext()) {
                val name = json.nextName()
                require(keys.add(name))
                when (name) {
                    "version" -> require(json.integer() == 2)
                    "records" -> readDays(json, zone, now, rows)
                    else -> json.skipValue()
                }
            }
            json.endObject()
            require(json.peek() == JsonToken.END_DOCUMENT)
            require("version" in keys && "records" in keys)
        }
        return rows
    }

    private fun JsonReader.integer(): Int {
        require(peek() == JsonToken.NUMBER)
        return nextString().toInt()
    }

    private fun readDays(json: JsonReader, zone: ZoneId, now: Instant, rows: MutableList<DaymarkRecord>) {
        val dates = mutableSetOf<LocalDate>()
        json.beginArray()
        while (json.hasNext()) {
            val fields = mutableMapOf<String, Int>()
            json.beginObject()
            while (json.hasNext()) {
                val name = json.nextName()
                when (name) {
                    "calendar", "zw", "yj" -> require(fields.put(name, json.integer()) == null)
                    else -> json.skipValue()
                }
            }
            json.endObject()
            val date = LocalDate.parse(fields.getValue("calendar").toString(), DateTimeFormatter.BASIC_ISO_DATE)
            require(dates.add(date) && dates.size <= RecordCsv.maxRecords)
            fun add(type: RecordType, count: Int) {
                require(count in 0..(RecordCsv.maxRecords - rows.size))
                if (count == 0) return
                val row = requireNotNull(DaymarkRecord.entry(0, type, date, zone, now, TimePrecision.UNKNOWN))
                repeat(count) { rows.add(row) }
            }
            add(RecordType.MASTURBATION, fields.getValue("zw"))
            add(RecordType.NOCTURNAL_EMISSION, fields.getValue("yj"))
        }
        json.endArray()
    }
}
