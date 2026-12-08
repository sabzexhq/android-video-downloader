package app.videodownloader.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import app.videodownloader.data.room.AppDatabase
import app.videodownloader.data.room.DownloadEntity
import app.videodownloader.data.room.DownloadStatus
import java.util.UUID

/** Enqueues downloads and owns the history rows in Room. */
class DownloadRepository(
    private val context: Context,
    private val database: AppDatabase
) {
    private val workManager = WorkManager.getInstance(context)

    suspend fun enqueue(
        media: ResolvedMedia,
        option: QualityOption,
        wifiOnly: Boolean = false
    ): String {
        val id = UUID.randomUUID().toString()
        val extension = when (option.kind) {
            MediaKind.AUDIO -> "mp3"
            MediaKind.PHOTO -> "jpg"
            MediaKind.VIDEO -> "mp4"
        }
        val safeTitle = media.title
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim().take(80).ifBlank { "video" }
        val fileName = "${safeTitle}_${option.label.replace(" ", "")}.$extension"
        val mimeType = when (option.kind) {
            MediaKind.AUDIO -> "audio/mpeg"
            MediaKind.PHOTO -> "image/jpeg"
            MediaKind.VIDEO -> "video/mp4"
        }
        database.downloadDao().insert(
            DownloadEntity(
                id = id,
                sourceUrl = media.sourceUrl,
                title = media.title,
                platform = media.platform.displayName,
                qualityLabel = option.label,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = option.sizeBytes ?: 0L,
                thumbnailUrl = media.thumbnailUrl
            )
        )
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_ID to id,
                    DownloadWorker.KEY_URL to option.url,
                    DownloadWorker.KEY_FILE_NAME to fileName,
                    DownloadWorker.KEY_MIME_TYPE to mimeType
                )
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(
                        if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                    )
                    .build()
            )
            .addTag("download-$id")
            .build()
        workManager.enqueueUniqueWork("download-$id", ExistingWorkPolicy.KEEP, request)
        return id
    }

    fun cancel(id: String) {
        workManager.cancelUniqueWork("download-$id")
    }

    suspend fun delete(id: String) {
        database.downloadDao().deleteById(id)
    }

    suspend fun markPaused(id: String) {
        val entity = database.downloadDao().getById(id) ?: return
        database.downloadDao().update(entity.copy(status = DownloadStatus.PAUSED))
    }
}
