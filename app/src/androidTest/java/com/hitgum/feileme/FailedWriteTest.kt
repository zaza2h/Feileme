package com.hitgum.feileme

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.hitgum.feileme.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assume.assumeTrue

class FailedWriteTest {
    @Test fun failedWriteKeepsLastGoodFile() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        // Opt in only on a disposable installation with one verified automatic backup.
        val expected = InstrumentationRegistry.getArguments().getString("testFolder")
        assumeTrue(expected != null && app.packageName.endsWith(".backuptest"))
        val folder = app.plan.getString("tree", null)!!
        check(Uri.parse(folder).lastPathSegment == "primary:Download/$expected")
        val last = app.plan.getString(folder, null)!!
        fun read() = app.contentResolver.openInputStream(Uri.parse(last))!!.use { Backup.read(it) }
        val original = read()
        check(original.records.isNotEmpty())
        val failure = runCatching {
            app.runBackup { uri ->
                app.contentResolver.openOutputStream(uri)!!.use { it.write(42) }
                error("interrupted")
            }
        }
        check(failure.exceptionOrNull()?.message == "interrupted")
        check(app.plan.getString(folder, null) == last)
        check(read() == original)
    }
}
