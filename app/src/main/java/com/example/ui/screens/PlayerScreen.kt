package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.VideoItem
import com.example.player.PlaybackUiState
import com.example.player.PlayerController
import com.example.ui.components.SourceBadge
import com.example.ui.components.TransportControlsRow
import com.example.ui.components.VideoListCard
import com.example.ui.components.VideoSeekBar
import com.example.ui.components.VolumeControlRow
import com.example.ui.theme.GlassControlBorder
import com.example.ui.theme.GlassControlSurface
import com.example.ui.theme.HorizonTeal
import com.example.ui.theme.ScrimDark
import com.example.ui.util.formatSpeed
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerController: PlayerController,
    playbackState: PlaybackUiState,
    activeVideo: VideoItem?,
    allVideos: List<VideoItem>,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onSelectVideo: (VideoItem) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }

    var showOverlay by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var isAdjustingVolume by remember { mutableStateOf(false) }

    // Manage fullscreen orientation and system bars safely
    DisposableEffect(isFullscreen, activity) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, view)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            onExitFullscreen()
        }
    }

    BackHandler {
        if (isFullscreen) {
            onExitFullscreen()
        } else {
            onBack()
        }
    }

    // Auto-hide video overlay after 3.5s while playing and not interacting
    LaunchedEffect(
        showOverlay,
        playbackState.isPlaying,
        isScrubbing,
        isAdjustingVolume,
        playbackState.errorMessage,
    ) {
        if (showOverlay && playbackState.isPlaying && !isScrubbing && !isAdjustingVolume && playbackState.errorMessage == null) {
            delay(3_500L)
            showOverlay = false
        }
    }

    // Transient skip feedback pill clear
    LaunchedEffect(playbackState.skipFeedbackToken) {
        if (playbackState.skipFeedbackMs != null) {
            delay(750L)
            playerController.clearSkipFeedback()
        }
    }

    val upNextVideos = remember(allVideos, activeVideo?.id) {
        allVideos.filter { it.id != activeVideo?.id }
    }

    fun tryEnterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else MaterialTheme.colorScheme.background)
            .then(
                if (isFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars),
            ),
    ) {
        // Video Viewport (16:9 in portrait, full screen in landscape fullscreen)
        Box(
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize().background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showOverlay = !showOverlay },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) {
                                playerController.skipBackward10s()
                            } else {
                                playerController.skipForward10s()
                            }
                            showOverlay = true
                        },
                    )
                },
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        player = playerController.exoPlayer
                    }
                },
                update = { playerView ->
                    if (playerView.player !== playerController.exoPlayer) {
                        playerView.player = playerController.exoPlayer
                    }
                    playerView.keepScreenOn = playbackState.isPlaying
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Double-tap / Skip Feedback Pill
            androidx.compose.animation.AnimatedVisibility(
                visible = playbackState.skipFeedbackMs != null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(
                        if ((playbackState.skipFeedbackMs ?: 0L) < 0L) {
                            Alignment.CenterStart
                        } else {
                            Alignment.CenterEnd
                        },
                    )
                    .padding(horizontal = 36.dp),
            ) {
                val isBack = (playbackState.skipFeedbackMs ?: 0L) < 0L
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(GlassControlSurface)
                        .border(1.dp, GlassControlBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isBack) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (isBack) "-10s" else "+10s",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }

            // Error Overlay
            playbackState.errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ScrimDark)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.player_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Button(
                            onClick = { playerController.retry() },
                            modifier = Modifier.testTag("player_retry_button"),
                        ) {
                            Text(stringResource(R.string.player_retry))
                        }
                    }
                }
            }

            // Translucent Control Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = showOverlay && playbackState.errorMessage == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.72f),
                                0.3f to Color.Black.copy(alpha = 0.25f),
                                0.7f to Color.Black.copy(alpha = 0.35f),
                                1f to Color.Black.copy(alpha = 0.85f),
                            ),
                        ),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) onExitFullscreen() else onBack()
                            },
                            modifier = Modifier.testTag("player_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = playbackState.currentVideoTitle.ifBlank { activeVideo?.title ?: "" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(
                                onClick = ::tryEnterPip,
                                modifier = Modifier.testTag("player_pip_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.action_pip),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("player_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = stringResource(R.string.action_fullscreen),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    // Center Play/Pause + Skip ±10s Overlay Controls
                    TransportControlsRow(
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        isEnded = playbackState.isEnded,
                        onSkipBack10s = {
                            playerController.skipBackward10s()
                            showOverlay = true
                        },
                        onTogglePlayPause = {
                            playerController.togglePlayPause()
                            showOverlay = true
                        },
                        onSkipForward10s = {
                            playerController.skipForward10s()
                            showOverlay = true
                        },
                        onOverlayStyle = true,
                        playButtonSize = if (isFullscreen) 72.dp else 60.dp,
                        skipButtonSize = if (isFullscreen) 56.dp else 48.dp,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    // Fullscreen bottom dock includes Seekbar + inline Volume Slider
                    if (isFullscreen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            VideoSeekBar(
                                positionMs = playbackState.positionMs,
                                bufferedMs = playbackState.bufferedMs,
                                durationMs = playbackState.durationMs,
                                onSeekTo = { playerController.seekTo(it) },
                                onDraggingChange = { isScrubbing = it },
                                onOverlayStyle = true,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VolumeControlRow(
                                    volume = playbackState.volume,
                                    isMuted = playbackState.isMuted,
                                    onVolumeChange = { playerController.setVolume(it) },
                                    onToggleMute = { playerController.toggleMute() },
                                    onInteractionChange = { isAdjustingVolume = it },
                                    onOverlayStyle = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { playerController.toggleLoop() },
                                    modifier = Modifier.testTag("overlay_loop_button"),
                                ) {
                                    Icon(
                                        imageVector = if (playbackState.isLooping) {
                                            Icons.Rounded.RepeatOne
                                        } else {
                                            Icons.Rounded.Repeat
                                        },
                                        contentDescription = stringResource(R.string.action_loop),
                                        tint = if (playbackState.isLooping) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.White
                                        },
                                    )
                                }
                                Text(
                                    text = formatSpeed(playbackState.playbackSpeed),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(GlassControlSurface)
                                        .clickable {
                                            val list = PlayerController.SPEED_OPTIONS
                                            val nextIdx = (list.indexOf(playbackState.playbackSpeed) + 1) % list.size
                                            playerController.setPlaybackSpeed(list[nextIdx])
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    } else {
                        // Subtle compact hint / seekbar inside portrait viewport bottom
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Double-tap sides to skip ±10s",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }

        // Portrait Dedicated Control Console & Queue
        if (!isFullscreen) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Title & Status Card
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeVideo?.let { SourceBadge(sourceType = it.parsedSourceType) }
                                activeVideo?.resolutionLabel?.let { res ->
                                    Text(
                                        text = res,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(5.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            val statusLabel = when {
                                playbackState.errorMessage != null -> "Error"
                                playbackState.isBuffering -> "Buffering"
                                playbackState.isEnded -> "Ended"
                                playbackState.isPlaying -> "Playing"
                                else -> "Paused"
                            }
                            val statusColor = when {
                                playbackState.errorMessage != null -> MaterialTheme.colorScheme.error
                                playbackState.isPlaying -> HorizonTeal
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                )
                            }
                        }

                        Text(
                            text = playbackState.currentVideoTitle.ifBlank { activeVideo?.title ?: "Select a video" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Always-visible Timeline & Primary Transport Controls Deck
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VideoSeekBar(
                                positionMs = playbackState.positionMs,
                                bufferedMs = playbackState.bufferedMs,
                                durationMs = playbackState.durationMs,
                                onSeekTo = { playerController.seekTo(it) },
                                onDraggingChange = { isScrubbing = it },
                                onOverlayStyle = false,
                            )

                            TransportControlsRow(
                                isPlaying = playbackState.isPlaying,
                                isBuffering = playbackState.isBuffering,
                                isEnded = playbackState.isEnded,
                                onSkipBack10s = { playerController.skipBackward10s() },
                                onTogglePlayPause = { playerController.togglePlayPause() },
                                onSkipForward10s = { playerController.skipForward10s() },
                                onOverlayStyle = false,
                                playButtonSize = 72.dp,
                                skipButtonSize = 56.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Always-visible Volume Adjustment Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.action_volume).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            VolumeControlRow(
                                volume = playbackState.volume,
                                isMuted = playbackState.isMuted,
                                onVolumeChange = { playerController.setVolume(it) },
                                onToggleMute = { playerController.toggleMute() },
                                onInteractionChange = { isAdjustingVolume = it },
                                onOverlayStyle = false,
                            )
                        }
                    }
                }

                // Speed & Loop Quick Strip
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_speed).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                FilterChip(
                                    selected = playbackState.isLooping,
                                    onClick = { playerController.toggleLoop() },
                                    label = { Text(if (playbackState.isLooping) "Loop On" else "Loop") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (playbackState.isLooping) {
                                                Icons.Rounded.RepeatOne
                                            } else {
                                                Icons.Rounded.Repeat
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("loop_toggle_chip"),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlayerController.SPEED_OPTIONS.forEach { speed ->
                                    val selected = kotlin.math.abs(playbackState.playbackSpeed - speed) < 0.01f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { playerController.setPlaybackSpeed(speed) },
                                        label = {
                                            Text(
                                                text = formatSpeed(speed),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier.testTag("speed_chip_${speed}"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Up Next Queue
                if (upNextVideos.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    items(upNextVideos, key = { it.id }) { video ->
                        VideoListCard(
                            video = video,
                            isCurrentlyPlaying = false,
                            onClick = { onSelectVideo(video) },
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
