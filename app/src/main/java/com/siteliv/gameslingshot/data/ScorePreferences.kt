package com.siteliv.gameslingshot.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "slingshot_prefs")

class ScorePreferences(private val context: Context) {

    private object Keys {
        val HIGH_SCORE = intPreferencesKey("bird_rescue_high_score")
        val SOUND_ENABLED = booleanPreferencesKey("bird_rescue_sound_enabled")
    }

    val highScoreFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.HIGH_SCORE] ?: 0
    }

    val soundEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SOUND_ENABLED] ?: true
    }

    suspend fun saveHighScore(score: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIGH_SCORE] ?: 0
            if (score > current) {
                prefs[Keys.HIGH_SCORE] = score
            }
        }
    }

    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }
}
