package com.hitgum.feileme.feature.home

import com.hitgum.feileme.data.FeilemeRecord
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

internal data class HomeGap(val duration: Duration, val estimated: Boolean)

private fun HomeGap?.including(candidate: HomeGap): HomeGap =
    if (this == null || candidate.duration > duration ||
        (candidate.duration == duration && estimated && !candidate.estimated)
    ) candidate else this

private fun gap(from: FeilemeRecord, end: ZonedDateTime, endExact: Boolean, zone: ZoneId): HomeGap {
    if (from.exact && endExact) {
        return HomeGap(Duration.between(from.time, end.toInstant()).coerceAtLeast(Duration.ZERO), false)
    }
    val days = ChronoUnit.DAYS.between(from.local(zone).toLocalDate(), end.toLocalDate())
    return HomeGap(Duration.ofDays(days.coerceAtLeast(0)), true)
}

internal data class GapHistory(val last: FeilemeRecord?, val completed: HomeGap?) {
    fun currentAt(now: ZonedDateTime): HomeGap? = last?.let { gap(it, now, true, now.zone) }

    fun longestAt(now: ZonedDateTime): HomeGap? =
        currentAt(now)?.let { completed.including(it) }
}

internal fun gapHistory(records: List<FeilemeRecord>, zone: ZoneId): GapHistory {
    var best: HomeGap? = null
    var last: FeilemeRecord? = null
    val ordered = if ((1 until records.size).all { records[it - 1].time <= records[it].time }) records
        else records.sortedBy { it.time }
    for (record in ordered) {
        val previous = last
        if (previous != null) {
            if (previous.exact && record.exact) {
                val elapsed = Duration.between(previous.time, record.time)
                if (best == null || elapsed > best.duration || (elapsed == best.duration && best.estimated)) {
                    best = HomeGap(elapsed, false)
                }
            } else {
                best = best.including(gap(previous, record.local(zone), record.exact, zone))
            }
        }
        // An unknown time can fall after an exact entry on the same day.
        if (previous == null || record.latestPossible > previous.latestPossible ||
            (record.latestPossible == previous.latestPossible && record.exact)
        ) last = record
    }
    return GapHistory(last, best)
}
