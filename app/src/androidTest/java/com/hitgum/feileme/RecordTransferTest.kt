package com.hitgum.feileme

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import com.hitgum.feileme.ui.components.FeilemeHaptics
import com.hitgum.feileme.ui.components.Haptic
import com.hitgum.feileme.ui.components.LocalHaptics
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.FeilemeRecord
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.data.RecordType
import com.hitgum.feileme.data.TimePrecision
import java.time.LocalDate
import java.time.ZoneId
import com.hitgum.feileme.feature.settings.*
import com.hitgum.feileme.ui.theme.FeilemeTheme
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecordTransferTest {
    @get:Rule val compose = createComposeRule()

    @Test fun retryFromFirstAndSubsequentReadFailures() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val name = UUID.randomUUID().toString()
        val broken = java.util.concurrent.atomic.AtomicBoolean(true)
        try {
            RecordStore(app, name, checkpoint = {
                if (it == "read" && broken.get()) error("unavailable")
            }).use { store ->
                compose.setContent {
                    FeilemeTheme(dynamicColor = false) {
                        FeilemeApp(72, {}, com.hitgum.feileme.ui.theme.ThemeMode.SYSTEM, {}, true, {},
                            com.hitgum.feileme.ui.theme.PaletteSettings(), {}, store)
                    }
                }
                compose.waitUntil(5000) { store.readFailure.value != null }
                val action = compose.onNodeWithText(app.getString(R.string.record_now))
                action.assertDoesNotExist()
                broken.set(false)
                compose.onNodeWithText("重试").performClick()
                compose.waitUntil(5000) { store.records.value != null }
                action.assertIsEnabled()
                broken.set(true)
                compose.runOnIdle { store.controller.refresh() }
                compose.waitUntil(5000) { store.readFailure.value != null }
                action.assertIsNotEnabled()
                broken.set(false)
                compose.onNodeWithText("重试").performClick()
                compose.waitUntil(5000) { store.readFailure.value == null }
                action.assertIsEnabled()
            }
        } finally {
            app.deleteDatabase(name)
        }
    }

    @Test fun previewReconfirmsAndKeepsUnselectedSettings() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val file = File.createTempFile("restore", ".flm", app.cacheDir)
        val name = UUID.randomUUID().toString()
        val prefs = app.getSharedPreferences(name, 0)
        val row = FeilemeRecord(0, Instant.EPOCH)
        try {
            RecordStore(app, name, prefs).use { store ->
                file.writeBytes(com.hitgum.feileme.data.Backup(listOf(row, row), mapOf("pure_black" to true)).encode())
                val model = RecordTransfer(app, store)
                compose.setContent { FeilemeTheme(dynamicColor = false) { TransferDialog(model) {} } }
                compose.runOnIdle { model.inspect(Uri.fromFile(file)) }
                compose.waitUntil(5000) { model.state is TransferState.Restore }
                compose.onNodeWithText("恢复偏好设置").performClick()
                runBlocking { store.merge(listOf(row)) }
                compose.onNodeWithText("确认恢复").performClick()
                compose.waitUntil(5000) { (model.state as? TransferState.Restore)?.changed == true }
                assertEquals(1, store.records.value!!.size)
                compose.onNodeWithText("确认恢复").performClick()
                compose.waitUntil(5000) { model.state is TransferState.Result }
                assertEquals(2, store.records.value!!.size)
                assertEquals(false, prefs.contains("pure_black"))
            }
        } finally {
            app.deleteSharedPreferences(name)
            app.deleteDatabase(name)
            file.delete()
        }
    }

    @Test fun zhengqiOnlyAddsMissingDailyCounts() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val file = File.createTempFile("backup", ".txt", app.cacheDir)
        val name = "${UUID.randomUUID()}.db"
        val zone = ZoneId.systemDefault()
        val date = LocalDate.of(2024, 2, 29)
        val original = FeilemeRecord(0, date.atTime(13, 0).atZone(zone).toInstant())
        val json = """{"version":2,"backup_time":"2024-03-02 00:00","first_start":20240229,
            "records":[{"calendar":20240229,"zw":2,"fs":1,"kh":0,"yj":1,"yy":0,"yw":0},
            {"calendar":20240301,"zw":0,"yj":0}]}"""
        try {
            RecordStore(app, name).use { store ->
                runBlocking { store.merge(listOf(original)) }
                val importer = RecordTransfer(app, store)
                compose.setContent { FeilemeTheme(dynamicColor = false) { TransferDialog(importer) {} } }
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
        val file = File.createTempFile("feileme", ".csv", app.cacheDir)
        val uri = Uri.fromFile(file)
        val source = "${UUID.randomUUID()}.db"
        val target = "${UUID.randomUUID()}.db"
        val record = FeilemeRecord(0, Instant.EPOCH)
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
                val haptics = FeilemeHaptics(perform = { events.add(it) })
                compose.setContent {
                    CompositionLocalProvider(LocalHaptics provides haptics) {
                        FeilemeTheme(dynamicColor = false) { TransferDialog(importer) {} }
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
