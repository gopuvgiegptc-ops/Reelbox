package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.ReelboxDatabase
import com.example.data.local.VideoDao
import com.example.data.model.VideoItem
import com.example.data.model.VideoSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class VideoRepository(
    private val context: Context,
    private val videoDao: VideoDao,
) {
    val allVideos: Flow<List<VideoItem>> = videoDao.observeAllVideos()
    val watchHistory: Flow<List<VideoItem>> = videoDao.observeHistory()

    suspend fun seedSamplesIfEmpty() = withContext(Dispatchers.IO) {
        ReelboxDatabase.legacySampleUriMap.forEach { (oldUri, newUri) ->
            videoDao.replaceUri(oldUri, newUri)
        }
        if (videoDao.countVideos() == 0) {
            videoDao.insertVideos(ReelboxDatabase.defaultSampleStreams)
        }
    }

    suspend fun getVideoById(id: Long): VideoItem? = withContext(Dispatchers.IO) {
        videoDao.getVideoById(id)
    }

    suspend fun addLocalVideo(uri: Uri): VideoItem = withContext(Dispatchers.IO) {
        val uriString = uri.toString()
        val existing = videoDao.getVideoByUri(uriString)
        if (existing != null) return@withContext existing

        val displayName = resolveDisplayName(uri) ?: "Local Video"
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
        val metadata = extractMetadata(uri)

        val item = VideoItem(
            title = cleanTitle,
            uri = uriString,
            sourceType = VideoSourceType.LOCAL.name,
            durationMs = metadata.durationMs,
            resolutionLabel = metadata.resolutionLabel,
            addedAt = System.currentTimeMillis(),
        )
        val newId = videoDao.insertVideo(item)
        item.copy(id = newId)
    }

    suspend fun addStreamUrl(url: String, customTitle: String?): VideoItem = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        val existing = videoDao.getVideoByUri(trimmedUrl)
        if (existing != null) return@withContext existing

        val inferredName = Uri.parse(trimmedUrl).lastPathSegment
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.replace('-', ' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "Network Stream"

        val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: inferredName
        val item = VideoItem(
            title = title,
            uri = trimmedUrl,
            sourceType = VideoSourceType.STREAM.name,
            addedAt = System.currentTimeMillis(),
        )
        val newId = videoDao.insertVideo(item)
        item.copy(id = newId)
    }

    suspend fun updatePlaybackProgress(id: Long, positionMs: Long, durationMs: Long) {
        withContext(Dispatchers.IO) {
            videoDao.updatePlaybackProgress(
                id = id,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                playedAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        videoDao.clearHistory()
    }

    suspend fun deleteVideo(id: Long) = withContext(Dispatchers.IO) {
        videoDao.deleteVideoById(id)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private data class ExtractedVideoMetadata(
        val durationMs: Long = 0L,
        val resolutionLabel: String? = null,
    )

    private fun extractMetadata(uri: Uri): ExtractedVideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val label = when {
                height >= 2160 -> "4K"
                height >= 1440 -> "1440p"
                height >= 1080 -> "1080p"
                height >= 720 -> "720p"
                height >= 480 -> "480p"
                else -> null
            }
            ExtractedVideoMetadata(durationMs = duration, resolutionLabel = label)
        } catch (_: Exception) {
            ExtractedVideoMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    companion object {
        fun isValidStreamUrl(input: String): Boolean {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return false
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
            val scheme = parsed.scheme?.lowercase()
            return (scheme == "http" || scheme == "https") && !parsed.host.isNullOrBlank()
        }
    }
}
