package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "toonmaker_prefs")

class StudioPreferencesStore(private val context: Context) {
    private val keyFps = intPreferencesKey("default_fps")
    private val keyAutoSave = booleanPreferencesKey("auto_save")
    private val keyOnionOpacity = floatPreferencesKey("onion_opacity")
    private val keySnapToGrid = booleanPreferencesKey("snap_to_grid")
    private val keyLanguage = stringPreferencesKey("default_language")

    val preferences: Flow<StudioPreferences> = context.studioDataStore.data.map { p ->
        StudioPreferences(
            defaultFps = p[keyFps] ?: 24,
            autoSave = p[keyAutoSave] ?: true,
            onionSkinOpacity = p[keyOnionOpacity] ?: 0.35f,
            snapToGrid = p[keySnapToGrid] ?: true,
            defaultLanguage = p[keyLanguage] ?: "English"
        )
    }

    suspend fun update(prefs: StudioPreferences) {
        context.studioDataStore.edit { p ->
            p[keyFps] = prefs.defaultFps.coerceIn(6, 60)
            p[keyAutoSave] = prefs.autoSave
            p[keyOnionOpacity] = prefs.onionSkinOpacity.coerceIn(0.1f, 0.9f)
            p[keySnapToGrid] = prefs.snapToGrid
            p[keyLanguage] = prefs.defaultLanguage
        }
    }
}

/**
 * Keeps optional user-supplied external API keys strictly local to this device's private storage.
 * Keys are never written to Firestore or included in project JSON exports.
 */
class LocalProviderKeyVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "toonmaker_provider_vault",
        Context.MODE_PRIVATE
    )

    fun saveApiKey(providerId: String, key: String) {
        if (key.isBlank()) {
            prefs.edit().remove("key_$providerId").apply()
        } else {
            prefs.edit().putString("key_$providerId", key.trim()).apply()
        }
    }

    fun getApiKey(providerId: String): String =
        prefs.getString("key_$providerId", "").orEmpty()

    fun hasApiKey(providerId: String): Boolean =
        getApiKey(providerId).isNotBlank()

    fun removeApiKey(providerId: String) {
        prefs.edit().remove("key_$providerId").apply()
    }
}
