package com.hitgum.feileme

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.*
import com.hitgum.feileme.feature.settings.RecordTransfer
import com.hitgum.feileme.feature.settings.TransferState
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WriteLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun recreateWhilePaused(stage: String, run: (RecordStore, () -> Unit) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = UUID.randomUUID().toString()
        val prefs = context.getSharedPreferences(name, 0)
        val started = CountDownLatch(1)
        val resume = CountDownLatch(1)
        try {
            RecordStore(context, name, prefs, checkpoint = {
                if (it == stage) {
                    started.countDown()
                    check(resume.await(30, TimeUnit.SECONDS))
                }
            }).use { store ->
                runBlocking { store.load() }
                run(store) {
                    try {
                        assertTrue(started.await(10, TimeUnit.SECONDS))
                        val scenario = compose.activityRule.scenario
                        scenario.recreate()
                        scenario.moveToState(Lifecycle.State.CREATED)
                        scenario.moveToState(Lifecycle.State.RESUMED)
                    } finally {
                        resume.countDown()
                    }
                }
            }
        } finally {
            resume.countDown()
            context.deleteDatabase(name)
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun saveFinishesOnceAfterRecreation() = recreateWhilePaused("committed") { store, recreate ->
        val edit = RecordEdit(RecordType.MASTURBATION, Instant.EPOCH, ZoneOffset.UTC, 2)
        compose.runOnIdle { repeat(3) { store.controller.save(edit) } }
        recreate()
        compose.waitUntil(5000) { !store.controller.saving.value }
        assertEquals(2, store.controller.feedback.value?.change?.added?.size)
        assertEquals(2, runBlocking { store.refresh().size })
    }

    @Test fun restoreFinishesOnceAfterRecreation() = recreateWhilePaused("records") { store, recreate ->
        val app = compose.activity.application
        val factory = viewModelFactory { initializer { RecordTransfer(app, store) } }
        fun retained() = ViewModelProvider(compose.activity, factory)["test", RecordTransfer::class.java]
        val model = compose.runOnIdle { retained() }
        val file = File.createTempFile("restore", ".flm", app.cacheDir)
        try {
            file.writeBytes(Backup(listOf(FeilemeRecord(0, Instant.EPOCH)), emptyMap()).encode())
            compose.runOnIdle { model.inspect(android.net.Uri.fromFile(file)) }
            compose.waitUntil(5000) { model.state is TransferState.Restore }
            compose.runOnIdle { model.restore(model.state as TransferState.Restore) }
            recreate()
            compose.runOnIdle { assertSame(model, retained()) }
            compose.waitUntil(5000) { model.state is TransferState.Result }
            assertEquals(TransferState.Result(R.string.restore_done, 1), model.state)
            assertEquals(1, runBlocking { store.refresh().size })
        } finally {
            file.delete()
        }
    }
}
