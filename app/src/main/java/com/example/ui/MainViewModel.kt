package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.network.ResolveResult
import com.example.data.network.VideoPreviewInfo
import com.example.data.network.VideoResolverService
import com.example.data.network.VideoStreamOption
import com.example.data.preferences.DownloadDirectoryConfig
import com.example.data.preferences.DownloadSettingsRepository
import com.example.data.repository.DownloadRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ResolveUiState {
    data object Idle : ResolveUiState
    data object Resolving : ResolveUiState
    data class PreviewReady(
        val preview: VideoPreviewInfo,
        val selectedOption: VideoStreamOption
    ) : ResolveUiState

    data class MetadataOnly(
        val preview: VideoPreviewInfo,
        val reason: String
    ) : ResolveUiState

    data class Error(val message: String) : ResolveUiState
}

enum class VaultFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    SAVED("Saved")
}

data class FullscreenVideo(
    val title: String,
    val subtitle: String,
    val uriString: String
)

data class SampleClip(
    val title: String,
    val badge: String,
    val url: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = DownloadRepository(application, database.downloadDao())
    private val downloadSettings = DownloadSettingsRepository(application)
    private val resolver = VideoResolverService()

    val directoryConfig: StateFlow<DownloadDirectoryConfig> = downloadSettings.directoryConfig

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _resolveState = MutableStateFlow<ResolveUiState>(ResolveUiState.Idle)
    val resolveState: StateFlow<ResolveUiState> = _resolveState.asStateFlow()

    private val _vaultFilter = MutableStateFlow(VaultFilter.ALL)
    val vaultFilter: StateFlow<VaultFilter> = _vaultFilter.asStateFlow()

    private val _fullscreenVideo = MutableStateFlow<FullscreenVideo?>(null)
    val fullscreenVideo: StateFlow<FullscreenVideo?> = _fullscreenVideo.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    val allDownloads: StateFlow<List<DownloadEntity>> = repository.allDownloads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredDownloads: StateFlow<List<DownloadEntity>> = combine(
        allDownloads,
        _vaultFilter
    ) { items, filter ->
        when (filter) {
            VaultFilter.ALL -> items
            VaultFilter.ACTIVE -> items.filter {
                it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.MUXING
            }
            VaultFilter.SAVED -> items.filter { it.status == DownloadStatus.COMPLETED }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeDownloadCount: StateFlow<Int> = allDownloads
        .combine(MutableStateFlow(Unit)) { items, _ ->
            items.count {
                it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.MUXING
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val sampleClips = listOf(
        SampleClip(
            title = "Big Buck Bunny (1080p)",
            badge = "FHD MP4",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        ),
        SampleClip(
            title = "Elephant Dream (HD)",
            badge = "HD MP4",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
        ),
        SampleClip(
            title = "For Bigger Blazes (720p)",
            badge = "HD MP4",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
        )
    )

    fun onUrlChanged(value: String) {
        _urlInput.value = value
        if (value.isBlank() && _resolveState.value is ResolveUiState.Error) {
            _resolveState.value = ResolveUiState.Idle
        }
    }

    fun clearInput() {
        _urlInput.value = ""
        _resolveState.value = ResolveUiState.Idle
    }

    fun handleIncomingSharedText(sharedText: String) {
        val cleaned = sharedText.trim()
        if (cleaned.isBlank()) return
        _urlInput.value = cleaned
        inspectUrl(cleaned)
    }

    fun inspectUrl(overrideUrl: String? = null) {
        val target = (overrideUrl ?: _urlInput.value).trim()
        if (overrideUrl != null) {
            _urlInput.value = overrideUrl
        }
        if (target.isBlank()) {
            _resolveState.value = ResolveUiState.Error("Paste a YouTube link or direct video URL first.")
            return
        }

        viewModelScope.launch {
            _resolveState.value = ResolveUiState.Resolving
            when (val result = resolver.resolve(target)) {
                is ResolveResult.Success -> {
                    val defaultOption = result.preview.streamOptions
                        .firstOrNull { it.resolutionHeight > 0 }
                        ?: result.preview.streamOptions.first()
                    _resolveState.value = ResolveUiState.PreviewReady(
                        preview = result.preview,
                        selectedOption = defaultOption
                    )
                }
                is ResolveResult.MetadataOnly -> {
                    _resolveState.value = ResolveUiState.MetadataOnly(
                        preview = result.preview,
                        reason = result.reason
                    )
                }
                is ResolveResult.Error -> {
                    _resolveState.value = ResolveUiState.Error(result.message)
                }
            }
        }
    }

    fun selectStreamOption(option: VideoStreamOption) {
        val current = _resolveState.value
        if (current is ResolveUiState.PreviewReady) {
            _resolveState.value = current.copy(selectedOption = option)
        }
    }

    fun startDownload() {
        val current = _resolveState.value
        if (current !is ResolveUiState.PreviewReady) return
        viewModelScope.launch {
            repository.enqueueDownload(current.preview, current.selectedOption)
            _events.emit("Queued \"${current.preview.title}\" (${current.selectedOption.label}) in background")
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _events.emit(message)
        }
    }

    fun cancelDownload(item: DownloadEntity) {
        viewModelScope.launch {
            repository.cancelDownload(item)
            _events.emit("Download cancelled")
        }
    }

    fun retryDownload(item: DownloadEntity) {
        viewModelScope.launch {
            repository.retryDownload(item)
            _events.emit("Retrying \"${item.title}\"")
        }
    }

    fun deleteDownload(item: DownloadEntity) {
        viewModelScope.launch {
            repository.deleteDownload(item)
            _events.emit("Removed from Vault")
        }
    }

    fun setVaultFilter(filter: VaultFilter) {
        _vaultFilter.value = filter
    }

    fun openFullscreenPreview(title: String, subtitle: String, uriString: String) {
        _fullscreenVideo.value = FullscreenVideo(title, subtitle, uriString)
    }

    fun closeFullscreenPreview() {
        _fullscreenVideo.value = null
    }

    fun selectDefaultMediaDirectory() {
        downloadSettings.setDefaultMedia()
        notifyMessage("Save directory set to Movies/TropoDownloader & Music/TropoDownloader")
    }

    fun selectDownloadsDirectory() {
        downloadSettings.setDownloadsFolder()
        notifyMessage("Save directory set to Download/TropoDownloader")
    }

    fun selectCustomDirectory(uri: Uri) {
        downloadSettings.setCustomDirectory(uri)
        val label = downloadSettings.currentConfig().displayPath
        notifyMessage("Save directory set to $label")
    }
}
