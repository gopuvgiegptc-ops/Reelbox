package com.example.ui.util

import androidx.annotation.DrawableRes
import com.example.R
import java.util.Locale

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSpeed(speed: Float): String {
    return if (speed % 1f == 0f) {
        String.format(Locale.US, "%.1fx", speed)
    } else {
        val formatted = String.format(Locale.US, "%.2f", speed).trimEnd('0')
        "${formatted}x"
    }
}

fun formatVolumePercent(volume: Float): String {
    val pct = (volume.coerceIn(0f, 1f) * 100f).toInt()
    return "$pct%"
}

@DrawableRes
fun resolveSampleThumbnail(thumbnailResName: String?): Int? {
    return when (thumbnailResName) {
        "img_sample_mountains" -> R.drawable.img_sample_mountains_1798002242504
        "img_sample_ocean" -> R.drawable.img_sample_ocean_1798002240815
        "img_sample_studio" -> R.drawable.img_sample_studio_1798002241101
        else -> null
    }
}
