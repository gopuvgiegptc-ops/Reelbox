package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GlassControlBorder
import com.example.ui.theme.GlassControlSurface
import com.example.ui.util.formatDuration
import com.example.ui.util.formatVolumePercent

@Composable
fun TransportControlsRow(
    isPlaying: Boolean,
    isBuffering: Boolean,
    isEnded: Boolean,
    onSkipBack10s: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipForward10s: () -> Unit,
    onOverlayStyle: Boolean = false,
    playButtonSize: Dp = 72.dp,
    skipButtonSize: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "play_scale",
    )

    val skipBg = if (onOverlayStyle) {
        GlassControlSurface
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val skipBorder = if (onOverlayStyle) {
        GlassControlBorder
    } else {
        MaterialTheme.colorScheme.outline
    }
    val skipTint = if (onOverlayStyle) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onSkipBack10s,
            shape = CircleShape,
            color = skipBg,
            modifier = Modifier
                .size(skipButtonSize)
                .border(1.dp, skipBorder, CircleShape)
                .testTag(if (onOverlayStyle) "overlay_skip_back_10" else "deck_skip_back_10"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Replay10,
                    contentDescription = stringResource(R.string.action_skip_back),
                    tint = skipTint,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        Surface(
            onClick = onTogglePlayPause,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = if (onOverlayStyle) 8.dp else 4.dp,
            interactionSource = playInteraction,
            modifier = Modifier
                .size(playButtonSize)
                .scale(playScale)
                .testTag(if (onOverlayStyle) "overlay_play_pause" else "deck_play_pause"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isBuffering -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 3.dp,
                        )
                    }
                    isEnded -> {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.action_replay),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    isPlaying -> {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.action_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.action_play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onSkipForward10s,
            shape = CircleShape,
            color = skipBg,
            modifier = Modifier
                .size(skipButtonSize)
                .border(1.dp, skipBorder, CircleShape)
                .testTag(if (onOverlayStyle) "overlay_skip_forward_10" else "deck_skip_forward_10"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Forward10,
                    contentDescription = stringResource(R.string.action_skip_forward),
                    tint = skipTint,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

@Composable
fun VideoSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    onOverlayStyle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(0L)
    val liveFraction = if (safeDuration > 0L) {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val bufferedFraction = if (safeDuration > 0L) {
        (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val sliderValue = if (isDragging) dragFraction else liveFraction
    val displayPosMs = if (isDragging && safeDuration > 0L) {
        (dragFraction * safeDuration).toLong()
    } else {
        positionMs
    }

    val textColor = if (onOverlayStyle) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedTextColor = if (onOverlayStyle) {
        Color.White.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val seekCd = stringResource(R.string.cd_seek_slider)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            // Buffered progress track layered cleanly beneath the Slider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (onOverlayStyle) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(bufferedFraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (onOverlayStyle) Color.White.copy(alpha = 0.42f)
                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                        ),
                )
            }

            Slider(
                value = sliderValue,
                enabled = safeDuration > 0L,
                onValueChange = { fraction ->
                    if (!isDragging) {
                        isDragging = true
                        onDraggingChange(true)
                    }
                    dragFraction = fraction
                },
                onValueChangeFinished = {
                    if (safeDuration > 0L) {
                        onSeekTo((dragFraction * safeDuration).toLong())
                    }
                    isDragging = false
                    onDraggingChange(false)
                },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = Color.Transparent,
                    disabledThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledActiveTrackColor = Color.Transparent,
                    disabledInactiveTrackColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = seekCd }
                    .testTag(if (onOverlayStyle) "overlay_seek_slider" else "deck_seek_slider"),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(displayPosMs),
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
            )
            Text(
                text = if (safeDuration > 0L) formatDuration(safeDuration) else "--:--",
                style = MaterialTheme.typography.labelMedium,
                color = mutedTextColor,
            )
        }
    }
}

@Composable
fun VolumeControlRow(
    volume: Float,
    isMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onInteractionChange: (Boolean) -> Unit = {},
    onOverlayStyle: Boolean = false,
    showPercentage: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val effectiveVolume = if (isMuted) 0f else volume.coerceIn(0f, 1f)
    val volumeIcon = when {
        effectiveVolume <= 0.001f -> Icons.AutoMirrored.Rounded.VolumeOff
        effectiveVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    val iconTint = when {
        effectiveVolume <= 0.001f -> MaterialTheme.colorScheme.error
        onOverlayStyle -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val textColor = if (onOverlayStyle) Color.White else MaterialTheme.colorScheme.onSurface
    val sliderCd = stringResource(R.string.cd_volume_slider)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier.testTag(
                if (onOverlayStyle) "overlay_mute_button" else "volume_mute_button",
            ),
        ) {
            Icon(
                imageVector = volumeIcon,
                contentDescription = stringResource(
                    if (effectiveVolume <= 0.001f) R.string.action_unmute else R.string.action_mute,
                ),
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
        }

        Slider(
            value = effectiveVolume,
            onValueChange = { value ->
                onInteractionChange(true)
                onVolumeChange(value)
            },
            onValueChangeFinished = {
                onInteractionChange(false)
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = if (effectiveVolume <= 0.001f) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = if (onOverlayStyle) {
                    Color.White.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = sliderCd }
                .testTag(if (onOverlayStyle) "overlay_volume_slider" else "volume_slider"),
        )

        if (showPercentage) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatVolumePercent(effectiveVolume),
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                modifier = Modifier.width(42.dp),
            )
        }
    }
}
