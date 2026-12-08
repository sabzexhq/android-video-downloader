package app.videodownloader.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.videodownloader.App
import app.videodownloader.R
import app.videodownloader.data.room.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * Foreground CoroutineWorker that streams a resolved media URL with OkHttp.
 * Strategy: download to a private `.part` file first (supports resume via
 * HTTP Range), then publish to the public Downloads folder via MediaStore
 * (API 29+) or direct file I/O (API 24–28). Progress is written to Room so
 * the UI observes it live.
 */
class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_ID = "id"
        const val KEY_URL = "url"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_MIME_TYPE = "mime_type"
        const val KEY_PROGRESS = "progress"
        const val CHANNEL_ID = "downloads"
        const val NOTIFICATION_ID = 1001
    }

    private val app = appContext.applicationContext as App
    private val downloadId: String = params.inputData.getString(KEY_ID) ?: ""
    private val url: String = params.inputData.getString(KEY_URL) ?: ""
    private val fileName: String = params.inputData.getString(KEY_FILE_NAME) ?: "video.mp4"
    private val mimeType: String = params.inputData.getString(KEY_MIME_TYPE) ?: "video/mp4"

    override suspend fun doWork(): Result {
        if (downloadId.isBlank() || url.isBlank()) return Result.failure()
        val dao = app.database.downloadDao()
        val partFile = File(app.cacheDir, "downloads/$downloadId.part").apply { parentFile?.mkdirs() }
        val resumedBytes = if (partFile.exists()) partFile.length() else 0L

        setForeground(getForegroundInfo())
        dao.updateProgress(downloadId, resumedBytes, DownloadStatus.ACTIVE)

        return try {
            val requestBuilder = Request.Builder().url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
            if (resumedBytes > 0) requestBuilder.header("Range", "bytes=$resumedBytes-")
            val response = app.okHttpClient.newCall(requestBuilder.build()).execute()
            if (!response.isSuccessful && response.code != 206) {
                dao.updateProgress(downloadId, resumedBytes, DownloadStatus.FAILED)
                return Result.retry()
            }
            val body = response.body ?: run {
                dao.updateProgress(downloadId, resumedBytes, DownloadStatus.FAILED)
                return Result.failure()
            }
            val total = (body.contentLength() + if (response.code == 206) resumedBytes else 0L)
                .takeIf { it > 0 } ?: -1L
            var downloaded = resumedBytes
            var lastReport = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                FileOutputStream(partFile, resumedBytes > 0 && response.code == 206).use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (isStopped) throw InterruptedException("cancelled")
                            out.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 500) {
                                lastReport = now
                                dao.updateProgress(downloadId, downloaded, DownloadStatus.ACTIVE)
                                setProgress(
                                    workDataOf(
                                        KEY_PROGRESS to if (total > 0) (downloaded * 100 / total).toInt() else 0
                                    )
                                )
                            }
                        }
                    }
                }
            }
            val published = publishFile(partFile, downloaded)
            dao.markCompleted(
                downloadId, DownloadStatus.COMPLETED,
                published.first, published.second, downloaded
            )
            partFile.delete()
            Result.success()
        } catch (e: InterruptedException) {
            // Cancelled (or paused) — keep the .part file so a resume can continue.
            dao.updateProgress(downloadId, partFile.length(), DownloadStatus.PAUSED)
            Result.success()
        } catch (e: Exception) {
            dao.updateProgress(downloadId, partFile.length(), DownloadStatus.FAILED)
            Result.retry()
        }
    }

    /** Moves the finished file into the public Downloads folder. Returns (contentUri, path). */
    private fun publishFile(partFile: File, size: Long): Pair<String?, String?> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
                put(MediaStore.Downloads.SIZE, size)
            }
            val resolver = applicationContext.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            resolver.openOutputStream(uri)?.use { out ->
                partFile.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString() to null
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            val dest = File(dir, fileName)
            partFile.copyTo(dest, overwrite = true)
            null to dest.absolutePath
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle(fileName)
            .setContentText(applicationContext.getString(R.string.downloading))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }
}
