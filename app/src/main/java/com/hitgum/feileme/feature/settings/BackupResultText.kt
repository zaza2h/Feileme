package com.hitgum.feileme.feature.settings

internal fun backupResultText(raw: String?): Pair<String, String?> {
    if (raw.isNullOrBlank()) return "等待首次备份" to null
    // Older versions stored a filename-style timestamp after a middle dot.
    val fields = raw.split("\n", " \u00b7 ", limit = 2)
    val time = fields.getOrNull(1)?.let {
        it.substringBefore(' ') + " " + it.substringAfter(' ').replace('-', ':')
    }
    return fields.first() to time
}
