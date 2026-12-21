package com.hitgum.feileme.feature.settings

internal enum class ReleaseStage { Stable, Beta, Alpha }

internal data class ReleaseNote(val version: String, val changes: List<String>)

// Keep legacy headings such as "Alpha 0.8" alongside "1.0.0 Beta 1".
private val versionHeading = Regex(
    """(?:(Alpha|Beta|正式版|Release|Stable)\s*)?v?\d+(?:\.\d+)*""",
    RegexOption.IGNORE_CASE
)
private val prereleaseHeading = Regex("""v?\d+(?:\.\d+)*\s+(Alpha|Beta)\s*\d+""", RegexOption.IGNORE_CASE)
private val versionNumber = Regex("""\d+""")

internal fun parseChangelog(text: String): Map<ReleaseStage, List<ReleaseNote>> {
    val groups = sortedMapOf<ReleaseStage, MutableList<ReleaseNote>>()
    var changes: MutableList<String>? = null
    for (raw in text.lineSequence()) {
        val line = raw.trim().removePrefix("\uFEFF")
        val match = prereleaseHeading.matchEntire(line) ?: versionHeading.matchEntire(line)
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
            versionNumber.findAll(note.version).joinToString(".") { it.value.padStart(10, '0') }
        }
    }
}
