package com.example.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentVideoId: Long? = null,
    val currentVideoTitle: String = "",
    val currentVideoUri: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val isLooping: Boolean = false,
    val errorMessage: String? = null,
    val skipFeedbackMs: Long? = null,
    val skipFeedbackToken: Int = 0,
) {
    val canSeek: Boolean get() = durationMs > 0L
}

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerController(
    context: Context,
    initialVolume: Float = 0.85f,
    initialSpeed: Float = 1.0f,
) {
    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("ReelboxPlayer/1.0 (Android)")
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(15_000)

    private val dataSourceFactory = DefaultDataSource.Factory(
        context.applicationContext,
        httpDataSourceFactory,
    )

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        .setSeekBackIncrementMs(SKIP_INTERVAL_MS)
        .setSeekForwardIncrementMs(SKIP_INTERVAL_MS)
        .build()
        .apply {
            volume = initialVolume.coerceIn(0f, 1f)
            setPlaybackSpeed(initialSpeed)
        }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionPollingJob: Job? = null
    private var lastNonZeroVolume: Float = initialVolume.coerceIn(0.1f, 1f)
    private var onProgressCheckpoint: ((videoId: Long, positionMs: Long, durationMs: Long) -> Unit)? = null

    private val _uiState = MutableStateFlow(
        PlaybackUiState(
            volume = initialVolume.coerceIn(0f, 1f),
            isMuted = initialVolume <= 0.001f,
            playbackSpeed = initialSpeed,
        ),
    )
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { state ->
                state.copy(
                    isPlaying = isPlaying,
                    isEnded = if (isPlaying) false else state.isEnded,
                )
            }
            if (isPlaying) {
                startPolling()
            } else {
                stopPolling()
                syncTimeline()
                emitCheckpoint()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val ended = playbackState == Player.STATE_ENDED
            _uiState.update { state ->
                state.copy(
                    isBuffering = buffering,
                    isEnded = ended,
                    errorMessage = if (playbackState == Player.STATE_READY) null else state.errorMessage,
                )
            }
            syncTimeline()
            if (ended) {
                emitCheckpoint()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val message = when (val cause = error.cause) {
                is HttpDataSource.InvalidResponseCodeException ->
                    "Server returned HTTP ${cause.responseCode}. Try another video or tap Retry."
                is HttpDataSource.HttpDataSourceException ->
                    "Network error while loading stream. Check connection and tap Retry."
                else -> error.localizedMessage ?: "Unable to play this video source."
            }
            _uiState.update { state ->
                state.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = message,
                )
            }
        }

        override fun onVolumeChanged(volume: Float) {
            _uiState.update { state ->
                state.copy(
                    volume = volume.coerceIn(0f, 1f),
                    isMuted = volume <= 0.001f,
                )
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
        }
    }

    init {
        exoPlayer.addListener(listener)
    }

    fun setProgressCheckpointListener(
        listener: (videoId: Long, positionMs: Long, durationMs: Long) -> Unit,
    ) {
        onProgressCheckpoint = listener
    }

    fun loadVideo(
        videoId: Long,
        title: String,
        uriString: String,
        startPositionMs: Long = 0L,
        knownDurationMs: Long = 0L,
        autoPlay: Boolean = true,
        speed: Float? = null,
    ) {
        val current = _uiState.value
        if (current.currentVideoId == videoId && current.currentVideoUri == uriString && current.errorMessage == null) {
            if (autoPlay && !exoPlayer.isPlaying) {
                exoPlayer.play()
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                currentVideoId = videoId,
                currentVideoTitle = title,
                currentVideoUri = uriString,
                positionMs = startPositionMs.coerceAtLeast(0L),
                bufferedMs = 0L,
                durationMs = knownDurationMs.coerceAtLeast(0L),
                isEnded = false,
                isBuffering = true,
                errorMessage = null,
            )
        }

        val mediaItem = MediaItem.fromUri(Uri.parse(uriString))
        exoPlayer.setMediaItem(mediaItem)
        if (startPositionMs > 0L) {
            exoPlayer.seekTo(startPositionMs)
        }
        if (speed != null) {
            exoPlayer.setPlaybackSpeed(speed)
        }
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.prepare()
    }

    fun retry() {
        val state = _uiState.value
        if (state.currentVideoUri.isBlank()) return
        _uiState.update { it.copy(errorMessage = null, isBuffering = true) }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun play() {
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.play()
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun replay() {
        exoPlayer.seekTo(0L)
        _uiState.update { it.copy(isEnded = false, positionMs = 0L) }
        exoPlayer.play()
    }

    fun togglePlayPause() {
        when {
            exoPlayer.playbackState == Player.STATE_ENDED -> replay()
            exoPlayer.isPlaying -> pause()
            else -> play()
        }
    }

    fun skipForward10s() {
        val duration = resolveDuration()
        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val target = if (duration > 0L) {
            (currentPos + SKIP_INTERVAL_MS).coerceAtMost(duration)
        } else {
            currentPos + SKIP_INTERVAL_MS
        }
        exoPlayer.seekTo(target)
        _uiState.update { state ->
            state.copy(
                positionMs = target,
                isEnded = duration > 0L && target >= duration,
                skipFeedbackMs = SKIP_INTERVAL_MS,
                skipFeedbackToken = state.skipFeedbackToken + 1,
            )
        }
        emitCheckpoint()
    }

    fun skipBackward10s() {
        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val target = (currentPos - SKIP_INTERVAL_MS).coerceAtLeast(0L)
        exoPlayer.seekTo(target)
        _uiState.update { state ->
            state.copy(
                positionMs = target,
                isEnded = false,
                skipFeedbackMs = -SKIP_INTERVAL_MS,
                skipFeedbackToken = state.skipFeedbackToken + 1,
            )
        }
        emitCheckpoint()
    }

    fun seekTo(positionMs: Long) {
        val duration = resolveDuration()
        val clamped = if (duration > 0L) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        exoPlayer.seekTo(clamped)
        _uiState.update { state ->
            state.copy(
                positionMs = clamped,
                isEnded = false,
            )
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            lastNonZeroVolume = clamped
        }
        exoPlayer.volume = clamped
        _uiState.update { state ->
            state.copy(
                volume = clamped,
                isMuted = clamped <= 0.001f,
            )
        }
    }

    fun toggleMute() {
        if (exoPlayer.volume > 0.001f) {
            lastNonZeroVolume = exoPlayer.volume.coerceIn(0.1f, 1f)
            setVolume(0f)
        } else {
            setVolume(lastNonZeroVolume.coerceIn(0.1f, 1f))
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        exoPlayer.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun toggleLoop() {
        val nextLoop = !_uiState.value.isLooping
        exoPlayer.repeatMode = if (nextLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _uiState.update { it.copy(isLooping = nextLoop) }
    }

    fun clearSkipFeedback() {
        _uiState.update { it.copy(skipFeedbackMs = null) }
    }

    fun persistProgressNow() {
        emitCheckpoint()
    }

    private fun startPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                syncTimeline()
                tickCount++
                if (tickCount % 12 == 0) {
                    emitCheckpoint()
                }
                delay(250L)
            }
        }
    }

    private fun stopPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    private fun syncTimeline() {
        val duration = resolveDuration()
        val position = exoPlayer.currentPosition.coerceAtLeast(0L)
        val buffered = exoPlayer.bufferedPosition.coerceAtLeast(0L)
        _uiState.update { state ->
            state.copy(
                positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                bufferedMs = if (duration > 0L) buffered.coerceAtMost(duration) else buffered,
                durationMs = if (duration > 0L) duration else state.durationMs,
            )
        }
    }

    private fun resolveDuration(): Long {
        val playerDuration = exoPlayer.duration
        return if (playerDuration != C.TIME_UNSET && playerDuration > 0L) {
            playerDuration
        } else {
            _uiState.value.durationMs
        }
    }

    private fun emitCheckpoint() {
        val state = _uiState.value
        val id = state.currentVideoId ?: return
        val duration = resolveDuration()
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (pos > 0L || duration > 0L) {
            onProgressCheckpoint?.invoke(id, pos, duration)
        }
    }

    fun release() {
        emitCheckpoint()
        stopPolling()
        exoPlayer.removeListener(listener)
        exoPlayer.release()
        scope.cancel()
    }

    companion object {
        const val SKIP_INTERVAL_MS = 10_000L
        val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    }
}
