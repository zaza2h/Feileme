package com.hitgum.feileme

import android.view.Window
import android.net.Uri
import android.view.WindowManager.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.hitgum.feileme.ui.components.FeilemeAlertDialog
import com.hitgum.feileme.ui.components.setBackdrop
import com.hitgum.feileme.ui.theme.FeilemeTheme
import com.hitgum.feileme.data.Backup
import com.hitgum.feileme.data.RecordStore
import com.hitgum.feileme.feature.settings.RecordTransfer
import com.hitgum.feileme.feature.settings.TransferDialog
import com.hitgum.feileme.feature.settings.TransferState
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DialogBackdropTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun restoreKeepsDialogThroughBusyAndResult() {
        val app = compose.activity.application
        val file = File.createTempFile("dialog", ".flm", app.cacheDir)
        val resume = CountDownLatch(1)
        val prefs = app.getSharedPreferences(file.name, 0)
        val store = RecordStore(app, file.name, prefs, checkpoint = {
            if (it == "records") check(resume.await(20, TimeUnit.SECONDS))
        })
        try {
            val transfer = RecordTransfer(app, store)
            file.writeBytes(Backup(emptyList(), emptyMap()).encode())
            compose.setContent {
                FeilemeTheme(dynamicColor = false) { TransferDialog(transfer) {} }
            }
            compose.runOnIdle { transfer.inspect(Uri.fromFile(file)) }
            compose.waitUntil(5000) { transfer.state is TransferState.Restore }
            fun dialogId() = compose.onNode(isDialog()).fetchSemanticsNode().id
            val original = dialogId()
            compose.onNodeWithText("确认恢复").performClick()
            compose.onNodeWithText(app.getString(R.string.transfer_busy)).assertIsDisplayed()
            assertEquals(original, dialogId())
            compose.runOnIdle { transfer.dismiss() }
            assertEquals(TransferState.Busy, transfer.state)
            resume.countDown()
            compose.waitUntil(5000) { transfer.state is TransferState.Result }
            assertEquals(TransferState.Result(R.string.restore_done, 0), transfer.state)
            assertEquals(original, dialogId())
        } finally {
            resume.countDown()
            store.close()
            app.deleteDatabase(file.name)
            app.deleteSharedPreferences(file.name)
            file.delete()
        }
    }

    @Test fun disablingBlurRestoresOriginalDimAndKeepsOtherFlags() {
        val params = LayoutParams()
        val flags = LayoutParams.FLAG_DIM_BEHIND or LayoutParams.FLAG_SECURE
        params.flags = flags
        params.setBackdrop(true, 60, .28f, .6f)
        assertEquals(flags or LayoutParams.FLAG_BLUR_BEHIND, params.flags)
        assertEquals(60, params.blurBehindRadius)
        assertEquals(.28f, params.dimAmount, .001f)
        params.setBackdrop(false, 60, .28f, .6f)
        assertEquals(flags, params.flags)
        assertEquals(0, params.blurBehindRadius)
        assertEquals(.6f, params.dimAmount, .001f)
    }

    @Test fun onlyDialogWindowUsesSystemBlur() {
        val visible = mutableStateOf(true)
        val dark = mutableStateOf(false)
        lateinit var dialog: Window
        val activity = compose.activity.window
        val flags = activity.attributes.flags
        compose.setContent {
            FeilemeTheme(darkTheme = dark.value, dynamicColor = false) {
                if (visible.value) FeilemeAlertDialog(
                    onDismissRequest = { visible.value = false },
                    confirmButton = { TextButton({ visible.value = false }) { Text("关闭") } },
                    text = {
                        val provider = LocalView.current.parent as DialogWindowProvider
                        SideEffect { dialog = provider.window }
                        Text("测试对话框")
                    }
                )
            }
        }
        compose.onNodeWithText("测试对话框").assertIsDisplayed()
        val radius = with(compose.density) { 20.dp.roundToPx() }
        for (night in listOf(false, true)) {
            compose.runOnIdle { dark.value = night }
            compose.runOnIdle {
                val enabled = dialog.windowManager.isCrossWindowBlurEnabled
                val params = dialog.attributes
                assertEquals(enabled, params.flags and LayoutParams.FLAG_BLUR_BEHIND != 0)
                assertEquals(if (enabled) radius else 0, params.blurBehindRadius)
                if (enabled) assertEquals(if (night) .38f else .28f, params.dimAmount, .001f)
            }
        }
        compose.onNodeWithText("关闭").performClick()
        compose.onNodeWithText("测试对话框").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(flags and LayoutParams.FLAG_BLUR_BEHIND, activity.attributes.flags and LayoutParams.FLAG_BLUR_BEHIND)
        }
    }
}
