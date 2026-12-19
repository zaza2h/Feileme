package io.github.zaza2h.hitgum.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val BandDays = 10
private const val BandCount = 10
private const val NewestWeightTenths = 30
private const val WeightStepTenths = 3

internal data class IndexBand(val youngestDays: Int, val count: Int, val scoreTenths: Int) {
    val oldestDays: Int get() = youngestDays + BandDays - 1
}

internal fun recordIndexBands(dates: List<LocalDate>, today: LocalDate): List<IndexBand> {
    val counts = IntArray(BandCount)
    for (date in dates) {
        val age = ChronoUnit.DAYS.between(date, today)
        if (age in 0L until (BandCount * BandDays).toLong()) {
            counts[(age / BandDays).toInt()]++
        }
    }
    return counts.indices.mapNotNull { band ->
        val count = counts[band]
        if (count == 0) null
        else IndexBand(band * BandDays, count, count * (NewestWeightTenths - band * WeightStepTenths))
    }
}
