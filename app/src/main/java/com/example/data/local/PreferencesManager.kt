package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "youtube_ms_prefs")

data class AppPreferences(
    val isDarkTheme: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val recentSearches: List<String> = emptyList()
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val RECENT_SEARCHES = stringSetPreferencesKey("recent_searches")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIME] ?: 0L,
            recentSearches = prefs[Keys.RECENT_SEARCHES]?.toList().orEmpty()
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = isDark
        }
    }

    suspend fun updateLastSync(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIME] = timestamp
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]?.toMutableSet() ?: mutableSetOf()
            current.add(clean)
            prefs[Keys.RECENT_SEARCHES] = current.toList().takeLast(8).toSet()
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }
}
