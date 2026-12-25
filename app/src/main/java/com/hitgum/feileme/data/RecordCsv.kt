package com.hitgum.feileme.data

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId

internal object RecordCsv {
    private const val header = "feileme_v1_type,time_utc,precision,latest_utc,recorded_zone"
    private const val timedHeader = "$header,duration_ms"
    private const val legacyHeader = "daymark_v1_type,time_utc,precision,latest_utc,recorded_zone"
    const val maxRecords = 50000

    fun write(records: List<FeilemeRecord>, output: OutputStream) {
        require(records.size in 1..maxRecords)
        val writer = output.bufferedWriter()
        val timed = records.any { it.durationMs != null }
        writer.write((if (timed) timedHeader else header) + "\r\n")
        for (r in records) {
            val duration = if (timed) ",${r.durationMs ?: ""}" else ""
            writer.write("${r.type},${r.time},${r.precision},${r.latestPossible},${r.recordedZone.orEmpty()}$duration\r\n")
        }
        writer.flush()
    }

    fun read(input: InputStream, now: Instant = Instant.now()): List<FeilemeRecord> {
        val reader = input.bufferedReader()
        // Bound each line before allocating an entire string for untrusted input.
        fun line(): String? {
            val buffer = StringBuilder()
            while (true) {
                val c = reader.read()
                if (c == -1 && buffer.isEmpty()) return null
                if (c == -1 || c == 10) return buffer.toString().removeSuffix("\r")
                require(buffer.length < 256)
                buffer.append(c.toChar())
            }
        }
        val sourceHeader = line()?.removePrefix("\uFEFF")
        val timed = sourceHeader == timedHeader
        require(timed || sourceHeader == header || sourceHeader == legacyHeader)
        return buildList {
            while (true) {
                val fields = line()?.split(',') ?: break
                require(size < maxRecords && fields.size == (if (timed) 6 else 5))
                val type = RecordType.valueOf(fields[0])
                val start = Instant.parse(fields[1])
                val precision = TimePrecision.valueOf(fields[2])
                val end = Instant.parse(fields[3])
                val zone = fields[4].ifEmpty { null }
                require(start <= end && end <= now)
                require(start.nano % 1000000 == 0 && end.nano % 1000000 == 0)
                val local = start.atZone(zone?.let(ZoneId::of) ?: ZoneId.systemDefault())
                require(local.year in 1..9999)
                val record = FeilemeRecord(0, start, type, precision, end, zone)
                if (record.exact) {
                    require(start == end && zone == null)
                } else {
                    require(zone != null)
                    require(record == FeilemeRecord.entry(
                        0, type, local.toLocalDate(), local.zone, end, precision, local.hour
                    ))
                }
                val duration = fields.getOrNull(5)?.ifEmpty { null }?.toLong()
                require(duration == null || (type == RecordType.MASTURBATION && duration >= 0))
                add(record.copy(durationMs = duration))
            }
            require(isNotEmpty())
        }
    }
}

// Match one occurrence at a time. Multiple entries can legitimately share a timestamp.
internal fun missingRecords(
    current: List<FeilemeRecord>, incoming: List<FeilemeRecord>, byDayIn: ZoneId? = null
): List<FeilemeRecord> {
    fun key(row: FeilemeRecord): Any = if (byDayIn == null) row.copy(id = 0)
        else row.local(byDayIn).toLocalDate() to row.type
    val counts = current.groupingBy(::key).eachCount().toMutableMap()
    return incoming.filter { record ->
        val key = key(record)
        val count = counts[key] ?: 0
        if (count > 0) counts[key] = count - 1
        count == 0
    }
}

