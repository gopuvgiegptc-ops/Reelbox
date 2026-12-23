package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.VideoItem
import com.example.data.model.VideoSourceType

@Database(entities = [VideoItem::class], version = 1, exportSchema = false)
abstract class ReelboxDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile
        private var INSTANCE: ReelboxDatabase? = null

        fun getInstance(context: Context): ReelboxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelboxDatabase::class.java,
                    "reelbox_library.db",
                ).build().also { INSTANCE = it }
            }
        }

        val legacySampleUriMap: Map<String, String> = mapOf(
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4" to
                "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4" to
                "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4" to
                "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
        )

        val defaultSampleStreams: List<VideoItem> = listOf(
            VideoItem(
                title = "Big Buck Bunny",
                uri = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                sourceType = VideoSourceType.SAMPLE.name,
                durationMs = 596_000L,
                thumbnailResName = "img_sample_mountains",
                resolutionLabel = "HD",
                addedAt = 1_700_000_003_000L,
            ),
            VideoItem(
                title = "Tears of Steel",
                uri = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
                sourceType = VideoSourceType.SAMPLE.name,
                durationMs = 734_000L,
                thumbnailResName = "img_sample_ocean",
                resolutionLabel = "HD",
                addedAt = 1_700_000_002_000L,
            ),
            VideoItem(
                title = "Sintel",
                uri = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
                sourceType = VideoSourceType.SAMPLE.name,
                durationMs = 888_000L,
                thumbnailResName = "img_sample_studio",
                resolutionLabel = "HD",
                addedAt = 1_700_000_001_000L,
            ),
        )
    }
}
