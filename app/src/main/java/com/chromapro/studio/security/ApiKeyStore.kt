package com.chromapro.studio.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.chromapro.studio.model.AppLanguage

/**
 * Local encrypted vault for storing the user's Gemini / Vertex API key (AQ. or AIza...)
 * using Android Keystore (AES-256-GCM). Never stores placeholder defaults.
 */
class ApiKeyStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy { createEncryptedPrefs() }

    fun getApiKey(): String? {
        val raw = prefs.getString(KEY_GEMINI_API, null)?.trim()
        if (raw.isNullOrEmpty() || isPlaceholderOrCorrupt(raw)) {
            if (!raw.isNullOrEmpty()) clearApiKey()
            return null
        }
        return raw
    }

    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    fun saveApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty() || isPlaceholderOrCorrupt(cleaned)) {
            clearApiKey()
        } else {
            prefs.edit().putString(KEY_GEMINI_API, cleaned).apply()
        }
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getLanguage(): AppLanguage {
        val tag = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.tag).orEmpty()
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.tag).apply()
    }

    private fun isPlaceholderOrCorrupt(value: String): Boolean {
        val lower = value.lowercase()
        return lower.contains("paste") ||
            lower.contains("your_api_key") ||
            lower.contains("placeholder") ||
            value.contains("••") ||
            value.contains('\n') ||
            value.contains('\r')
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        return try {
            buildEncryptedPrefs()
        } catch (_: Exception) {
            // Recover gracefully if Android Keystore key was invalidated across OS restore
            appContext.deleteSharedPreferences(PREFS_FILE)
            buildEncryptedPrefs()
        }
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val PREFS_FILE = "chroma_pro_secure_vault"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_APP_LANGUAGE = "app_language_tag"
    }
}
