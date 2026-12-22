package com.hitgum.feileme.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val BandDays = 7
private const val DecayDays = 10
private const val HistoryDays = 100
private const val BandCount = (HistoryDays + BandDays - 1) / BandDays
private const val NewestWeightTenths = 30
private const val WeightStepTenths = 3

internal data class IndexBand(val youngestDays: Int, val count: Int, val scoreTenths: Int) {
    val oldestDays: Int get() = minOf(youngestDays + BandDays, HistoryDays) - 1
}

internal fun recordIndexBands(dates: List<LocalDate>, today: LocalDate): List<IndexBand> {
    val counts = IntArray(BandCount)
    val scores = IntArray(BandCount)
    for (date in dates) {
        val age = ChronoUnit.DAYS.between(date, today)
        if (age in 0L until HistoryDays.toLong()) {
            val band = age.toInt() / BandDays
            counts[band]++
            // A weekly group can span two different index weights.
            scores[band] += NewestWeightTenths - (age.toInt() / DecayDays) * WeightStepTenths
        }
    }
    return counts.indices.mapNotNull { band ->
        val count = counts[band]
        if (count == 0) null
        else IndexBand(band * BandDays, count, scores[band])
    }
}

// Each ten-day window contributes one step of the remaining weight.
// Upper bounds include every occurrence on a repeated date.
internal fun indexScoreTenths(sortedDays: LongArray, today: Long): Int {
    fun through(day: Long): Int {
        var low = 0
        var high = sortedDays.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sortedDays[mid] <= day) low = mid + 1 else high = mid
        }
        return low
    }
    val end = through(today)
    var score = 0
    for (age in DecayDays..HistoryDays step DecayDays) {
        score += (end - through(today - age)) * WeightStepTenths
    }
    return score
}
