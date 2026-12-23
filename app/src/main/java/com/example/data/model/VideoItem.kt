package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VideoSourceType {
    LOCAL,
    STREAM,
    SAMPLE,
}

@Entity(tableName = "videos")
data class VideoItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,
    val sourceType: String = VideoSourceType.LOCAL.name,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val thumbnailResName: String? = null,
    val resolutionLabel: String? = null,
) {
    val parsedSourceType: VideoSourceType
        get() = runCatching { VideoSourceType.valueOf(sourceType) }.getOrDefault(VideoSourceType.LOCAL)

    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
