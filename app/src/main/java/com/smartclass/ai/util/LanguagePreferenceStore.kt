package com.smartclass.ai.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "language_prefs")

/**
 * Persists the user-selected language code ("en", "uz", "ru") in two places:
 *
 *  • DataStore — for reactive UI consumption (Flow-based)
 *  • SharedPreferences — for synchronous reads inside [attachBaseContext],
 *    which runs before coroutines are available
 */
object LanguagePreferenceStore {

    private val DS_KEY = stringPreferencesKey("selected_language")

    private const val SP_NAME = "lang_sync"
    private const val SP_KEY  = "selected_language"

    // ── Reactive ────────────────────────────────────────────────────

    fun getLanguageFlow(context: Context): Flow<String> =
        context.applicationContext.dataStore.data.map { prefs ->
            prefs[DS_KEY] ?: "en"
        }

    // ── Synchronous (for attachBaseContext) ──────────────────────────

    fun getLanguageSync(context: Context): String =
        context.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)
            .getString(SP_KEY, "en") ?: "en"

    /** Returns true if the user has ever explicitly chosen a language. */
    fun isLanguageSelected(context: Context): Boolean =
        context.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE).contains(SP_KEY)

    // ── Write ────────────────────────────────────────────────────────

    /** Persists [code] to both DataStore and SharedPreferences. */
    suspend fun saveLanguage(context: Context, code: String) {
        val appContext = context.applicationContext
        appContext.dataStore.edit { prefs -> prefs[DS_KEY] = code }
        appContext.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SP_KEY, code)
            .apply()
    }
}
