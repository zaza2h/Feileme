package io.github.zaza2h.hitgum

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import io.github.zaza2h.hitgum.ui.components.DaymarkHaptics
import io.github.zaza2h.hitgum.ui.components.Haptic
import io.github.zaza2h.hitgum.ui.components.LocalHaptics
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import io.github.zaza2h.hitgum.data.DaymarkRecord
import io.github.zaza2h.hitgum.data.RecordStore
import io.github.zaza2h.hitgum.data.RecordType
import io.github.zaza2h.hitgum.data.TimePrecision
import java.time.LocalDate
import java.time.ZoneId
import io.github.zaza2h.hitgum.feature.settings.*
import io.github.zaza2h.hitgum.ui.theme.DaymarkTheme
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecordTransferTest {
    @get:Rule val compose = createComposeRule()

    @Test fun zhengqiOnlyAddsMissingDailyCounts() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val file = File.createTempFile("backup", ".txt", app.cacheDir)
        val name = "${UUID.randomUUID()}.db"
        val zone = ZoneId.systemDefault()
        val date = LocalDate.of(2024, 2, 29)
        val original = DaymarkRecord(0, date.atTime(13, 0).atZone(zone).toInstant())
        val json = """{"version":2,"backup_time":"2024-03-02 00:00","first_start":20240229,
            "records":[{"calendar":20240229,"zw":2,"fs":1,"kh":0,"yj":1,"yy":0,"yw":0},
            {"calendar":20240301,"zw":0,"yj":0}]}"""
        try {
            RecordStore(app, name).use { store ->
                runBlocking { store.merge(listOf(original)) }
                val importer = RecordTransfer(app, store)
                compose.setContent { DaymarkTheme(dynamicColor = false) { TransferDialog(importer) {} } }
                fun read(text: String): TransferState? {
                    file.writeText(text)
                    compose.runOnIdle { importer.preview(Uri.fromFile(file), fromZhengqi = true) }
                    compose.waitUntil(5000) { importer.state != TransferState.Busy }
                    return importer.state
                }
                for (bad in listOf(json.dropLast(1), json.replace("20240301", "20240230"),
                    json.replace("20240301", "20240229"), json.replace("\"zw\":2", "\"zw\":-1"),
                    json.replace("\"version\":2", "\"version\":3"))) {
                    assertEquals(TransferState.Result(R.string.zhengqi_failure), read(bad))
                }
                assertEquals(2, (read("\uFEFF$json") as TransferState.Preview).added)
                assertEquals(1, store.records.value!!.size)
                compose.onNodeWithText("确认合并").performClick()
                compose.waitUntil(5000) { importer.state is TransferState.Result }
                assertEquals(TransferState.Result(R.string.nothing_new, 3), read(json))
                val rows = store.records.value!!
                assertEquals(3, rows.size)
                assertEquals(original.time, rows.single { it.exact }.time)
                assertEquals(1, rows.count { it.type == RecordType.NOCTURNAL_EMISSION })
                assertEquals(2, rows.count { it.precision == TimePrecision.UNKNOWN && it.local(zone).toLocalDate() == date })
            }
        } finally {
            file.delete()
            app.deleteDatabase(name)
        }
    }

    @Test fun exportPreviewCancelAndMerge() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val file = File.createTempFile("daymark", ".csv", app.cacheDir)
        val uri = Uri.fromFile(file)
        val source = "${UUID.randomUUID()}.db"
        val target = "${UUID.randomUUID()}.db"
        val record = DaymarkRecord(0, Instant.EPOCH)
        try {
            RecordStore(app, source).use { store ->
                runBlocking { store.merge(listOf(record)) }
                val exporter = RecordTransfer(app, store)
                compose.runOnIdle { exporter.export(uri) }
                compose.waitUntil(5000) { exporter.state is TransferState.Result }
                assertEquals(TransferState.Result(R.string.export_success, 1), exporter.state)
            }
            RecordStore(app, target).use { store ->
                val importer = RecordTransfer(app, store)
                val events = mutableListOf<Haptic>()
                val haptics = DaymarkHaptics(perform = { events.add(it) })
                compose.setContent {
                    CompositionLocalProvider(LocalHaptics provides haptics) {
                        DaymarkTheme(dynamicColor = false) { TransferDialog(importer) {} }
                    }
                }
                val missing = Uri.fromFile(File(app.cacheDir, UUID.randomUUID().toString()))
                compose.runOnIdle { importer.preview(missing) }
                compose.waitUntil(5000) { importer.state is TransferState.Result }
                compose.runOnIdle { assertEquals(listOf(Haptic.Failure), events) }
                fun preview() {
                    compose.runOnIdle { importer.preview(uri) }
                    compose.waitUntil(5000) { importer.state is TransferState.Preview }
                }
                preview()
                compose.onNodeWithText("取消").performClick()
                assertEquals(0, runBlocking { store.load().size })
                preview()
                compose.onNodeWithText("确认合并").performClick()
                compose.waitUntil(5000) { importer.state is TransferState.Result }
                assertEquals(TransferState.Result(R.string.import_success, 1), importer.state)
                compose.runOnIdle { assertEquals(listOf(Haptic.Failure, Haptic.Confirm), events) }
                assertEquals(record, store.records.value!!.single().copy(id = 0))
            }
        } finally {
            file.delete()
            app.deleteDatabase(source)
            app.deleteDatabase(target)
        }
    }
}
