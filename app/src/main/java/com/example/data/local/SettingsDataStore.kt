package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "ludo_settings")

data class LudoPreferences(
    val hapticsEnabled: Boolean = true,
    val autoMoveSingleChoice: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val soundVolume: Float = 0.90f
)

data class GuestStats(
    val wins: Long = 0L,
    val gamesPlayed: Long = 0L,
    val captures: Long = 0L
)

class SettingsRepository(private val context: Context) {

    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val autoMoveKey = booleanPreferencesKey("auto_move_single")
    private val soundKey = booleanPreferencesKey("sound_enabled")
    private val soundVolumeKey = floatPreferencesKey("sound_volume")

    private val guestWinsKey = longPreferencesKey("guest_wins")
    private val guestGamesKey = longPreferencesKey("guest_games_played")
    private val guestCapturesKey = longPreferencesKey("guest_captures")

    val preferencesFlow: Flow<LudoPreferences> = context.settingsDataStore.data.map { prefs ->
        LudoPreferences(
            hapticsEnabled = prefs[hapticsKey] ?: true,
            autoMoveSingleChoice = prefs[autoMoveKey] ?: true,
            soundEffectsEnabled = prefs[soundKey] ?: true,
            soundVolume = (prefs[soundVolumeKey] ?: 0.90f).coerceIn(0f, 1f)
        )
    }

    val guestStatsFlow: Flow<GuestStats> = context.settingsDataStore.data.map { prefs ->
        GuestStats(
            wins = prefs[guestWinsKey] ?: 0L,
            gamesPlayed = prefs[guestGamesKey] ?: 0L,
            captures = prefs[guestCapturesKey] ?: 0L
        )
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[hapticsKey] = enabled }
    }

    suspend fun setAutoMoveSingleChoice(enabled: Boolean) {
        context.settingsDataStore.edit { it[autoMoveKey] = enabled }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[soundKey] = enabled }
    }

    suspend fun setSoundVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        context.settingsDataStore.edit { it[soundVolumeKey] = clamped }
    }

    suspend fun recordGuestMatchStats(won: Boolean, capturesEarned: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[guestGamesKey] = (prefs[guestGamesKey] ?: 0L) + 1L
            if (won) {
                prefs[guestWinsKey] = (prefs[guestWinsKey] ?: 0L) + 1L
            }
            prefs[guestCapturesKey] = (prefs[guestCapturesKey] ?: 0L) + capturesEarned.coerceAtLeast(0).toLong()
        }
    }
}
