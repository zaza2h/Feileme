package io.github.zaza2h.hitgum.feature.home

import io.github.zaza2h.hitgum.data.DaymarkRecord
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

internal data class HomeGap(val duration: Duration, val estimated: Boolean)

private fun HomeGap?.including(candidate: HomeGap): HomeGap =
    if (this == null || candidate.duration > duration ||
        (candidate.duration == duration && estimated && !candidate.estimated)
    ) candidate else this

private fun gap(from: DaymarkRecord, end: ZonedDateTime, endExact: Boolean, zone: ZoneId): HomeGap {
    if (from.exact && endExact) {
        return HomeGap(Duration.between(from.time, end.toInstant()).coerceAtLeast(Duration.ZERO), false)
    }
    val days = ChronoUnit.DAYS.between(from.local(zone).toLocalDate(), end.toLocalDate())
    return HomeGap(Duration.ofDays(days.coerceAtLeast(0)), true)
}

internal data class GapHistory(val last: DaymarkRecord?, val completed: HomeGap?) {
    fun longestAt(now: ZonedDateTime): HomeGap? =
        if (last == null) null else completed.including(gap(last, now, true, now.zone))
}

internal fun gapHistory(records: List<DaymarkRecord>, zone: ZoneId): GapHistory {
    var best: HomeGap? = null
    var last: DaymarkRecord? = null
    for (record in records.sortedBy { it.time }) {
        val previous = last
        if (previous != null) {
            best = best.including(gap(previous, record.local(zone), record.exact, zone))
        }
        // An unknown time can fall after an exact entry on the same day.
        if (previous == null || record.latestPossible > previous.latestPossible ||
            (record.latestPossible == previous.latestPossible && record.exact)
        ) last = record
    }
    return GapHistory(last, best)
}
