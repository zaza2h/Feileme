package com.hitgum.feileme.data

import java.io.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class TimePrecision { EXACT, HOUR, PERIOD, UNKNOWN }

internal data class FeilemeRecord(
    val id: Long,
    // For partial times this is only the lower bound, never an observed instant.
    val time: Instant,
    val type: RecordType = RecordType.MASTURBATION,
    val precision: TimePrecision = TimePrecision.EXACT,
    val latestPossible: Instant = time,
    val recordedZone: String? = null,
    val durationMs: Long? = null
) : Serializable {
    val exact get() = precision == TimePrecision.EXACT
    fun local(zone: ZoneId) = time.atZone(recordedZone?.let(ZoneId::of) ?: zone)

    companion object {
        fun entry(id: Long, type: RecordType, date: LocalDate, zone: ZoneId, now: Instant,
                  precision: TimePrecision, hour: Int = 0, minute: Int = 0): FeilemeRecord? {
            val startHour = when (precision) {
                TimePrecision.UNKNOWN -> 0
                TimePrecision.PERIOD -> hour / 6 * 6
                else -> hour
            }
            val local = date.atTime(startHour, if (precision == TimePrecision.EXACT) minute else 0)
            val start = local.atZone(zone)
            if (start.toLocalDate() != date || start.toInstant() > now) return null
            if (precision == TimePrecision.EXACT) {
                if (start.toLocalDateTime() != local) return null
                return FeilemeRecord(id, start.toInstant(), type)
            }
            val hours = when (precision) {
                TimePrecision.HOUR -> 1L
                TimePrecision.PERIOD -> 6L
                else -> 24L
            }
            val end = local.plusHours(hours).atZone(zone).toInstant().minusMillis(1)
            if (end < start.toInstant()) return null
            return FeilemeRecord(id, start.toInstant(), type, precision,
                Instant.ofEpochMilli(minOf(now, end).toEpochMilli()), zone.id)
        }
    }
}

// Only count gaps whose endpoints are known and cannot have another event between them.
internal fun completedGaps(records: List<FeilemeRecord>): MutableList<Duration> {
    val result = mutableListOf<Duration>()
    var previous: Instant? = null
    var uncertainUntil = Instant.MIN
    val chronological = if ((1 until records.size).any { records[it].time < records[it - 1].time })
        records.sortedBy { it.time } else records
    for (record in chronological) {
        if (!record.exact) {
            uncertainUntil = maxOf(uncertainUntil, record.latestPossible)
            previous = null
        } else {
            previous?.let { if (it > uncertainUntil) result.add(Duration.between(it, record.time)) }
            previous = record.time
        }
    }
    return result
}
