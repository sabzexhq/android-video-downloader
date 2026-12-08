package app.videodownloader.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.videodownloader.SharedLinkStore
import app.videodownloader.data.datastore.SettingsRepository
import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.Platform
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import app.videodownloader.download.DownloadRepository
import app.videodownloader.resolver.PlatformDetector
import app.videodownloader.resolver.ResolverChain
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ResolveState {
    data object Idle : ResolveState
    data object Loading : ResolveState
    data class Success(val media: ResolvedMedia) : ResolveState
    data class Error(val message: String) : ResolveState
}

data class HomeUiState(
    val url: String = "",
    val platform: Platform = Platform.UNKNOWN,
    val resolveState: ResolveState = ResolveState.Idle,
    val showQualitySheet: Boolean = false,
    val selectedOption: QualityOption? = null,
    val clipboardUrl: String? = null,
    val justDownloaded: Boolean = false
)

class HomeViewModel(
    private val resolverChain: ResolverChain,
    private val downloadRepository: DownloadRepository,
    private val settingsRepository: SettingsRepository,
    private val sharedLinkStore: SharedLinkStore,
    private val adsManager: app.videodownloader.ads.AdsManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sharedLinkStore.sharedUrl.collect { url ->
                if (url != null) {
                    sharedLinkStore.consume()
                    onUrlChanged(url)
                    fetch(url)
                }
            }
        }
    }

    fun onUrlChanged(url: String) {
        _uiState.update {
            it.copy(
                url = url,
                platform = if (PlatformDetector.isValidUrl(url)) PlatformDetector.detect(url)
                else Platform.UNKNOWN,
                resolveState = if (it.resolveState is ResolveState.Success &&
                    it.url != url
                ) ResolveState.Idle else it.resolveState,
                clipboardUrl = null
            )
        }
    }

    fun onClipboardUrlFound(url: String) {
        if (_uiState.value.url.isBlank()) {
            _uiState.update { it.copy(clipboardUrl = url) }
        }
    }

    fun pasteClipboardUrl() {
        val url = _uiState.value.clipboardUrl ?: return
        onUrlChanged(url)
        fetch(url)
    }

    fun fetch(url: String = _uiState.value.url) {
        val trimmed = url.trim()
        if (!PlatformDetector.isValidUrl(trimmed)) {
            _uiState.update { it.copy(resolveState = ResolveState.Error("invalid")) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(resolveState = ResolveState.Loading) }
            val result = resolverChain.resolve(trimmed)
            result.onSuccess { media ->
                _uiState.update { it.copy(resolveState = ResolveState.Success(media)) }
            }.onFailure { e ->
                _uiState.update { it.copy(resolveState = ResolveState.Error(e.message ?: "error")) }
            }
        }
    }

    fun openQualitySheet() {
        _uiState.update { state ->
            val media = (state.resolveState as? ResolveState.Success)?.media
            state.copy(
                showQualitySheet = true,
                selectedOption = media?.bestVideo ?: media?.qualities?.firstOrNull()
            )
        }
    }

    fun dismissQualitySheet() {
        _uiState.update { it.copy(showQualitySheet = false) }
    }

    fun selectOption(option: QualityOption) {
        _uiState.update { it.copy(selectedOption = option) }
    }

    /** Starts the download for the chosen option (or the recommended one). */
    fun download(option: QualityOption? = null) {
        val media = (_uiState.value.resolveState as? ResolveState.Success)?.media ?: return
        val chosen = option ?: _uiState.value.selectedOption ?: media.bestVideo
            ?: media.qualities.firstOrNull() ?: return
        viewModelScope.launch {
            val wifiOnly = settingsRepository.getWifiOnly()
            downloadRepository.enqueue(media, chosen, wifiOnly)
            _uiState.update { it.copy(showQualitySheet = false, justDownloaded = true) }
        }
    }

    /** Quick download: skip the picker using the default quality setting. */
    fun quickDownload() {
        val media = (_uiState.value.resolveState as? ResolveState.Success)?.media ?: return
        viewModelScope.launch {
            val defaultQuality = settingsRepository.getDefaultQuality()
            val chosen = when (defaultQuality) {
                "audio" -> media.bestAudio ?: media.bestVideo
                "720p" -> media.qualities.firstOrNull {
                    it.kind == MediaKind.VIDEO && it.label.contains("720")
                } ?: media.bestVideo
                "1080p" -> media.qualities.firstOrNull {
                    it.kind == MediaKind.VIDEO && it.label.contains("1080")
                } ?: media.bestVideo
                else -> media.bestVideo
            } ?: media.qualities.firstOrNull() ?: return@launch
            val wifiOnly = settingsRepository.getWifiOnly()
            downloadRepository.enqueue(media, chosen, wifiOnly)
            _uiState.update { it.copy(justDownloaded = true) }
        }
    }

    fun consumeDownloadedFlag() {
        _uiState.update { it.copy(justDownloaded = false) }
    }
}
