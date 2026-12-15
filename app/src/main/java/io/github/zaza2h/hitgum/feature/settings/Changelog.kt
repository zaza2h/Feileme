package io.github.zaza2h.hitgum.feature.settings

internal enum class ReleaseStage { Stable, Beta, Alpha }

internal data class ReleaseNote(val version: String, val changes: List<String>)

// Version headings may be "Alpha 0.6", "Beta 1.0", "正式版 1.0" or simply "1.0".
private val versionHeading = Regex(
    """(?:(Alpha|Beta|正式版|Release|Stable)\s*)?[vV]?(\d+(?:\.\d+)*)""",
    RegexOption.IGNORE_CASE
)

internal fun parseChangelog(text: String): Map<ReleaseStage, List<ReleaseNote>> {
    val groups = sortedMapOf<ReleaseStage, MutableList<ReleaseNote>>()
    var changes: MutableList<String>? = null
    for (raw in text.lineSequence()) {
        val line = raw.trim().removePrefix("\uFEFF")
        val match = versionHeading.matchEntire(line)
        if (match != null) {
            val stage = when (match.groupValues[1].lowercase()) {
                "alpha" -> ReleaseStage.Alpha
                "beta" -> ReleaseStage.Beta
                else -> ReleaseStage.Stable
            }
            changes = mutableListOf()
            groups.getOrPut(stage) { mutableListOf() }.add(ReleaseNote(line, changes))
        } else if (line.startsWith("- ")) {
            changes?.add(line.removePrefix("- ").trim())
        }
    }
    // Compare numeric components so 0.10 precedes 0.9.
    return groups.mapValues { (_, notes) ->
        notes.sortedByDescending { note ->
            note.version.dropWhile { !it.isDigit() }.split('.').joinToString(".") { it.padStart(10, '0') }
        }
    }
}
