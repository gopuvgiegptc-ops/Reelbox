package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlayerPreferences
import com.example.data.local.ReelboxDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.VideoItem
import com.example.data.model.VideoSourceType
import com.example.data.repository.VideoRepository
import com.example.player.PlaybackUiState
import com.example.player.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    LOCAL("Local"),
    STREAMS("Streams"),
    SAMPLES("Samples"),
}

data class LibraryUiState(
    val allVideos: List<VideoItem> = emptyList(),
    val filteredVideos: List<VideoItem> = emptyList(),
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val isLoading: Boolean = true,
)

class ReelboxViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ReelboxDatabase.getInstance(application)
    private val repository = VideoRepository(application, database.videoDao())
    private val prefsRepository = UserPreferencesRepository(application)

    val playerController = PlayerController(application)

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    private val _activeVideo = MutableStateFlow<VideoItem?>(null)
    val activeVideo: StateFlow<VideoItem?> = _activeVideo.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    val playbackState: StateFlow<PlaybackUiState> = playerController.uiState

    val preferences: StateFlow<PlayerPreferences> = prefsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerPreferences(),
    )

    val libraryState: StateFlow<LibraryUiState> = combine(
        repository.allVideos,
        _selectedFilter,
    ) { videos, filter ->
        val filtered = when (filter) {
            LibraryFilter.ALL -> videos
            LibraryFilter.LOCAL -> videos.filter { it.parsedSourceType == VideoSourceType.LOCAL }
            LibraryFilter.STREAMS -> videos.filter { it.parsedSourceType == VideoSourceType.STREAM }
            LibraryFilter.SAMPLES -> videos.filter { it.parsedSourceType == VideoSourceType.SAMPLE }
        }
        LibraryUiState(
            allVideos = videos,
            filteredVideos = filtered,
            selectedFilter = filter,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState(),
    )

    val historyVideos: StateFlow<List<VideoItem>> = repository.watchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    init {
        playerController.setProgressCheckpointListener { videoId, positionMs, durationMs ->
            viewModelScope.launch {
                repository.updatePlaybackProgress(videoId, positionMs, durationMs)
            }
        }

        viewModelScope.launch {
            repository.seedSamplesIfEmpty()
            val prefs = prefsRepository.preferences.first()
            playerController.setVolume(prefs.defaultVolume)
            playerController.setPlaybackSpeed(prefs.defaultSpeed)
        }
    }

    fun selectFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun openVideo(video: VideoItem, forceAutoPlay: Boolean = false) {
        viewModelScope.launch {
            val prefs = prefsRepository.preferences.first()
            val latest = repository.getVideoById(video.id) ?: video
            _activeVideo.value = latest
            val shouldResume = prefs.resumePosition &&
                latest.lastPositionMs > 2_000L &&
                (latest.durationMs <= 0L || latest.lastPositionMs < latest.durationMs - 3_000L)
            val startPos = if (shouldResume) latest.lastPositionMs else 0L
            playerController.loadVideo(
                videoId = latest.id,
                title = latest.title,
                uriString = latest.uri,
                startPositionMs = startPos,
                knownDurationMs = latest.durationMs,
                autoPlay = forceAutoPlay || prefs.autoPlayOnOpen,
                speed = prefs.defaultSpeed,
            )
        }
    }

    fun handlePickedLocalVideo(uri: Uri, onVideoReady: (VideoItem) -> Unit) {
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val item = repository.addLocalVideo(uri)
            openVideo(item, forceAutoPlay = true)
            onVideoReady(item)
        }
    }

    fun addAndPlayStreamUrl(url: String, title: String?, onVideoReady: (VideoItem) -> Unit) {
        viewModelScope.launch {
            val item = repository.addStreamUrl(url, title)
            openVideo(item, forceAutoPlay = true)
            onVideoReady(item)
        }
    }

    fun removeVideo(video: VideoItem) {
        viewModelScope.launch {
            if (_activeVideo.value?.id == video.id) {
                playerController.pause()
                _activeVideo.value = null
            }
            repository.deleteVideo(video.id)
            _userMessage.value = "Removed \"${video.title}\""
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _userMessage.value = "Watch history cleared"
        }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _isFullscreen.value = fullscreen
    }

    fun toggleFullscreen() {
        _isFullscreen.value = !_isFullscreen.value
    }

    fun setVolume(volume: Float) {
        playerController.setVolume(volume)
    }

    fun setAutoPlayOnOpen(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoPlayOnOpen(enabled) }
    }

    fun setResumePosition(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setResumePosition(enabled) }
    }

    fun setDefaultSpeed(speed: Float) {
        viewModelScope.launch {
            prefsRepository.setDefaultSpeed(speed)
            playerController.setPlaybackSpeed(speed)
        }
    }

    fun setDefaultVolume(volume: Float) {
        viewModelScope.launch {
            prefsRepository.setDefaultVolume(volume)
            playerController.setVolume(volume)
        }
    }

    fun consumeMessage() {
        _userMessage.value = null
    }

    fun onHostPause() {
        playerController.persistProgressNow()
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
