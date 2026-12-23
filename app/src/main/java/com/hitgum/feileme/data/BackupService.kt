package com.hitgum.feileme.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private const val jobId = 207
internal val Context.plan get() = getSharedPreferences("backup_plan", Context.MODE_PRIVATE)
private const val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

internal fun Context.configureBackup(tree: Uri?, keep: Int) {
    val scheduler = getSystemService(JobScheduler::class.java)
    val old = plan.getString("tree", null)?.let(Uri::parse)
    if (tree == null) {
        scheduler.cancel(jobId)
    } else {
        require(keep in 1..30)
        contentResolver.takePersistableUriPermission(tree, access)
        val info = JobInfo.Builder(jobId, ComponentName(this, BackupService::class.java))
            .setPeriodic(TimeUnit.DAYS.toMillis(1))
            .setPersisted(true)
            .build()
        check(scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS)
    }
    plan.edit().putString("tree", tree?.toString()).putInt("keep", keep)
        .apply { if (old != tree) remove("status") }.apply()
    if (old != null && old != tree) {
        runCatching { contentResolver.releasePersistableUriPermission(old, access) }
    }
}

private fun timestamp() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))

internal suspend fun Context.runBackup(
    plan: android.content.SharedPreferences = this.plan,
    create: (Uri) -> Uri = { parent ->
        checkNotNull(DocumentsContract.createDocument(contentResolver, parent,
            "application/octet-stream", "飞了么-自动-${timestamp()}.flm"))
    },
    remove: (Uri) -> Boolean = { DocumentsContract.deleteDocument(contentResolver, it) },
    write: suspend (Uri) -> Unit = { writeBackup(it, RecordStore.get(this)) }
) {
    val folder = plan.getString("tree", null) ?: return
    val tree = Uri.parse(folder)
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val uri = create(parent)
    try {
        write(uri)
        currentCoroutineContext().ensureActive()
        check(plan.getString("tree", null) == folder)
    } catch (e: Exception) {
        runCatching { remove(uri) }
        throw e
    }

    // Track only documents created by this installation. Never scan or prune by filename.
    val history = listOf(uri.toString()) + plan.getString(folder, "").orEmpty()
        .split('\n').filter { it.isNotBlank() && it != uri.toString() }
    val keep = plan.getInt("keep", 7)
    check(plan.edit().putString(folder, history.joinToString("\n")).commit())
    val pending = history.drop(keep).filterNot {
        currentCoroutineContext().ensureActive()
        runCatching { remove(Uri.parse(it)) }
            .getOrElse { error -> error is java.io.FileNotFoundException }
    }
    val status = if (pending.isEmpty()) "备份成功" else "备份成功，部分旧文件未清理"
    plan.edit().putString(folder, (history.take(keep) + pending).joinToString("\n"))
        .putString("status", "$status\n${timestamp()}").apply()
}

class BackupService : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = CoroutineScope(Dispatchers.Main).launch {
            try {
                withContext(Dispatchers.IO) { runBackup() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                plan.edit().putString("status", "备份失败，请检查目录权限和空间\n${timestamp()}").apply()
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}
