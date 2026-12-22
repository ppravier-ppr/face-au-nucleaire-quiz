package org.voixdunucleaire.faceaunucleaire.quiz.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_quiz_preferences"
)

data class UserPreferences(
    val poolMode: QuestionPoolMode = QuestionPoolMode.NEW_ONLY,
    val seededCatalogVersion: String = "",
    val lastSyncTimestamp: Long = 0L,
    val lastSyncSummary: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val POOL_MODE = stringPreferencesKey("question_pool_mode")
        val SEEDED_CATALOG_VERSION = stringPreferencesKey("seeded_catalog_version")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val LAST_SYNC_SUMMARY = stringPreferencesKey("last_sync_summary")
    }

    val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            poolMode = QuestionPoolMode.fromStored(prefs[Keys.POOL_MODE]),
            seededCatalogVersion = prefs[Keys.SEEDED_CATALOG_VERSION].orEmpty(),
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L,
            lastSyncSummary = prefs[Keys.LAST_SYNC_SUMMARY].orEmpty()
        )
    }

    suspend fun currentPreferences(): UserPreferences = preferences.first()

    suspend fun setPoolMode(mode: QuestionPoolMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.POOL_MODE] = mode.name
        }
    }

    suspend fun setSeededCatalogVersion(version: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.SEEDED_CATALOG_VERSION] = version
        }
    }

    suspend fun recordSyncResult(timestamp: Long, summary: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp
            prefs[Keys.LAST_SYNC_SUMMARY] = summary
        }
    }
}
