package com.hitgum.feileme

import com.hitgum.feileme.data.*
import java.io.ByteArrayOutputStream
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class RecordCsvTest {
    private val now = Instant.parse("2025-01-01T12:00:00.123Z")
    private val exact = FeilemeRecord(0, now)
    private fun csv(rows: List<FeilemeRecord>) = ByteArrayOutputStream().also {
        RecordCsv.write(rows, it)
    }.toString("UTF-8")

    @Test fun roundTripAllPrecisionsAndTypes() {
        val rows = listOf(exact) + TimePrecision.entries.map {
            FeilemeRecord.entry(0, RecordType.NOCTURNAL_EMISSION, LocalDate.of(2024, 11, 3),
                ZoneId.of("America/New_York"), now, it, 1, 15)!!
        }
        assertEquals(rows, RecordCsv.read(csv(rows).byteInputStream(), now))
    }

    @Test fun importsLegacyCsvAndAlwaysExportsCurrentHeader() {
        val legacy = "daymark_v1_type,time_utc,precision,latest_utc,recorded_zone\r\n" +
            "MASTURBATION,$now,EXACT,$now,\r\n"
        for (prefix in listOf("", "\uFEFF")) {
            val imported = RecordCsv.read((prefix + legacy).byteInputStream(), now)
            assertEquals(listOf(exact), imported)
            assertEquals(legacy.replaceFirst("daymark_v1_type", "feileme_v1_type"), csv(imported))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecordCsv.read(legacy.replace("_v1_", "_v2_").byteInputStream(), now)
        }
    }

    @Test fun invalidFilesRejectTheWholeBatch() {
        val valid = csv(listOf(exact))
        for (bad in listOf("", "other", valid + "bad", valid + "a".repeat(300),
            valid.replace("EXACT", "UNKNOWN"), valid.replace("2025", "2026"),
            valid.replace("MASTURBATION", "invalid"))) {
            assertThrows(Exception::class.java) { RecordCsv.read(bad.byteInputStream(), now) }
        }
    }

    @Test fun matchesOccurrencesIgnoringDatabaseIds() {
        val other = exact.copy(type = RecordType.NOCTURNAL_EMISSION)
        val rows = listOf(exact, exact, other)
        assertEquals(listOf(exact, other), missingRecords(listOf(exact.copy(id = 5)), rows))
        assertTrue(missingRecords(rows, rows).isEmpty())
    }
}
