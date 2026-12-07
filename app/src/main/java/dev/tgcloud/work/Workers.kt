package dev.tgcloud.work

import android.app.Notification
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.work.*
import dev.tgcloud.Graph
import dev.tgcloud.core.Limits
import dev.tgcloud.core.Tg
import dev.tgcloud.data.FileEntity
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

private fun fgInfo(ctx: Context, title: String, pct: Int, id: Int): ForegroundInfo {
    val n: Notification = NotificationCompat.Builder(ctx, "transfers")
        .setSmallIcon(android.R.drawable.stat_sys_upload)
        .setContentTitle(title)
        .setProgress(100, pct, pct == 0)
        .setOngoing(true).setOnlyAlertOnce(true).build()
    return ForegroundInfo(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
}

private fun request(clazz: Class<out CoroutineWorker>, data: Data, tag: String) =
    OneTimeWorkRequest.Builder(clazz)
        .setInputData(data)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .addTag(tag)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()

fun enqueueUpload(ctx: Context, uri: Uri, name: String) {
    // Unique work per URI => no duplicate uploads.
    WorkManager.getInstance(ctx).enqueueUniqueWork(
        "up-$uri", ExistingWorkPolicy.KEEP,
        request(UploadWorker::class.java, workDataOf("uri" to uri.toString(), "name" to name), "upload")
    )
}

fun enqueueDownload(ctx: Context, messageId: Long, fileId: Int, name: String, mime: String) {
    WorkManager.getInstance(ctx).enqueueUniqueWork(
        "down-$messageId", ExistingWorkPolicy.KEEP,
        request(DownloadWorker::class.java,
            workDataOf("fileId" to fileId, "name" to name, "mime" to mime), "download")
    )
}

/**
 * Uploads to Saved Messages (peer = self) via TDLib sendMessage + InputFileLocal.
 * TDLib internally chunks large files into 512 KB parts (upload.saveBigFilePart) — official API only.
 */
class UploadWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        return try {
            val uri = inputData.getString("uri")!!.toUri()
            val name = inputData.getString("name") ?: "file"
            val cr = applicationContext.contentResolver
            val size = cr.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
            val me = Tg.me()
            if (!Limits.ok(size, me.isPremium))
                return Result.failure(workDataOf("err" to "File exceeds the ${Limits.limitLabel(me.isPremium)} Telegram limit"))
            val nid = uri.hashCode()
            setForeground(fgInfo(applicationContext, "Uploading $name", 0, nid))

            val tmp = File(applicationContext.cacheDir, "up_${UUID.randomUUID()}")
            cr.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }

            coroutineScope {
                val progress = launch {
                    Tg.files.filter { it.file.local.path == tmp.path }.collect { u ->
                        val total = if (u.file.expectedSize > 0) u.file.expectedSize else u.file.size
                        val pct = if (total > 0) (u.file.remote.uploadedSize * 100 / total).toInt().coerceIn(0, 100) else 0
                        setProgress(workDataOf("name" to name, "pct" to pct))
                        setForeground(fgInfo(applicationContext, "Uploading $name", pct, nid))
                    }
                }
                val content = TdApi.InputMessageDocument(
                    TdApi.InputFileLocal(tmp.path),
                    null,
                    false,
                    TdApi.FormattedText(name, null)
                )
                val msg = Tg.execRetry(TdApi.SendMessage().apply { chatId = me.id; inputMessageContent = content })
                progress.cancel()
                tmp.delete()
                val doc = (msg.content as? TdApi.MessageDocument)?.document
                Graph.repo.save(
                    FileEntity(msg.id, doc?.document?.id ?: 0, doc?.fileName ?: name,
                        size, doc?.mimeType ?: "", msg.date * 1000L)
                )
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 5) Result.retry()
            else Result.failure(workDataOf("err" to (e.message ?: "Upload failed")))
        }
    }
}

/** Downloads via TDLib downloadFile, then copies to public Downloads (MediaStore). */
class DownloadWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result = try {
        val fileId = inputData.getInt("fileId", 0)
        val name = inputData.getString("name") ?: "file"
        val mime = inputData.getString("mime") ?: "application/octet-stream"
        val nid = fileId
        setForeground(fgInfo(applicationContext, "Downloading $name", 0, nid))

        coroutineScope {
            val progress = launch {
                Tg.files.filter { it.file.id == fileId }.collect { u ->
                    val total = if (u.file.expectedSize > 0) u.file.expectedSize else u.file.size
                    val pct = if (total > 0) (u.file.local.downloadedSize * 100 / total).toInt().coerceIn(0, 100) else 0
                    setProgress(workDataOf("name" to name, "pct" to pct))
                    setForeground(fgInfo(applicationContext, "Downloading $name", pct, nid))
                }
            }
            val f = Tg.execRetry(TdApi.DownloadFile(fileId, 32, 0, 0, true))
            progress.cancel()
            val cr = applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val out = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            cr.openOutputStream(out)!!.use { o -> File(f.local.path).inputStream().use { it.copyTo(o) } }
        }
        Result.success(workDataOf("path" to Tg.exec(TdApi.GetFile(fileId)).local.path))
    } catch (e: Exception) {
        if (runAttemptCount < 5) Result.retry()
        else Result.failure(workDataOf("err" to (e.message ?: "Download failed")))
    }
}
