package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reelboxDataStore: DataStore<Preferences> by preferencesDataStore(name = "reelbox_prefs")

data class PlayerPreferences(
    val autoPlayOnOpen: Boolean = true,
    val resumePosition: Boolean = true,
    val defaultSpeed: Float = 1.0f,
    val defaultVolume: Float = 0.85f,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val AUTO_PLAY = booleanPreferencesKey("auto_play_on_open")
        val RESUME_POSITION = booleanPreferencesKey("resume_position")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DEFAULT_VOLUME = floatPreferencesKey("default_volume")
    }

    val preferences: Flow<PlayerPreferences> = context.reelboxDataStore.data.map { prefs ->
        PlayerPreferences(
            autoPlayOnOpen = prefs[Keys.AUTO_PLAY] ?: true,
            resumePosition = prefs[Keys.RESUME_POSITION] ?: true,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            defaultVolume = (prefs[Keys.DEFAULT_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
        )
    }

    suspend fun setAutoPlayOnOpen(enabled: Boolean) {
        context.reelboxDataStore.edit { it[Keys.AUTO_PLAY] = enabled }
    }

    suspend fun setResumePosition(enabled: Boolean) {
        context.reelboxDataStore.edit { it[Keys.RESUME_POSITION] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.reelboxDataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
    }

    suspend fun setDefaultVolume(volume: Float) {
        context.reelboxDataStore.edit { it[Keys.DEFAULT_VOLUME] = volume.coerceIn(0f, 1f) }
    }
}
