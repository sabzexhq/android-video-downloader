package app.videodownloader.ui.downloads

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.videodownloader.ads.AdsManager
import app.videodownloader.data.datastore.SettingsRepository
import app.videodownloader.data.room.AppDatabase
import app.videodownloader.data.room.DownloadEntity
import app.videodownloader.data.room.DownloadStatus
import app.videodownloader.download.DownloadRepository
import app.videodownloader.resolver.ResolverChain
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class DownloadsViewModel(
    private val database: AppDatabase,
    private val downloadRepository: DownloadRepository,
    private val resolverChain: ResolverChain,
    private val settingsRepository: SettingsRepository,
    private val adsManager: AdsManager
) : ViewModel() {

    val activeDownloads: StateFlow<List<DownloadEntity>> =
        database.downloadDao().observeActive()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadEntity>> =
        database.downloadDao().observeCompleted()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val seenCompleted = mutableSetOf<String>()

    init {
        // Interstitial after a completed download — capped at 1 per 3 downloads.
        viewModelScope.launch {
            completedDownloads.collect { list ->
                for (item in list) {
                    if (seenCompleted.add(item.id)) {
                        val count = settingsRepository.incrementDownloadsSinceInterstitial()
                        if (count >= 3) {
                            settingsRepository.resetDownloadsSinceInterstitial()
                            if (!settingsRepository.isAdFree()) {
                                adsManager.showInterstitialIfLoaded()
                            }
                        }
                    }
                }
            }
        }
    }

    fun cancel(id: String) {
        downloadRepository.cancel(id)
        viewModelScope.launch {
            val entity = database.downloadDao().getById(id) ?: return@launch
            database.downloadDao().update(entity.copy(status = DownloadStatus.CANCELLED))
        }
    }

    fun pause(id: String) {
        downloadRepository.cancel(id)
        viewModelScope.launch { downloadRepository.markPaused(id) }
    }

    /** Resume re-resolves the source link (CDN URLs are short-lived) and re-enqueues. */
    fun resume(id: String) {
        viewModelScope.launch {
            val entity = database.downloadDao().getById(id) ?: return@launch
            val result = resolverChain.resolve(entity.sourceUrl)
            result.onSuccess { media ->
                val option = media.qualities.firstOrNull { it.label == entity.qualityLabel }
                    ?: media.bestVideo ?: media.qualities.firstOrNull() ?: return@launch
                downloadRepository.enqueue(media, option, settingsRepository.getWifiOnly())
                database.downloadDao().deleteById(id)
            }.onFailure {
                database.downloadDao().update(entity.copy(status = DownloadStatus.FAILED))
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            lastDeleted = database.downloadDao().getById(id)
            downloadRepository.delete(id)
        }
    }

    /** Restores the last deleted history row (the file itself stays on disk). */
    fun undoDelete() {
        val entity = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch { database.downloadDao().insert(entity) }
    }

    private var lastDeleted: DownloadEntity? = null

    /** Opens the finished file with the system viewer/player. */
    fun openFile(context: Context, entity: DownloadEntity) {
        val uri: Uri? = entity.contentUri?.let { Uri.parse(it) }
            ?: entity.filePath?.let { path ->
                FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", File(path)
                )
            }
        if (uri == null) return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entity.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun shareFile(context: Context, entity: DownloadEntity) {
        val uri: Uri? = entity.contentUri?.let { Uri.parse(it) }
            ?: entity.filePath?.let { path ->
                FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", File(path)
                )
            }
        if (uri == null) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = entity.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0 -> "—"
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024 * 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
        else -> "%.1f GB".format(bytes / 1024f / 1024f / 1024f)
    }
}
