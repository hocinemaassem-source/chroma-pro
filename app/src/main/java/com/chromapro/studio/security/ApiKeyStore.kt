package com.chromapro.studio.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.model.AppLanguage

data class ApiKeySaveResult(
    val success: Boolean,
    val sanitizedKey: String?,
    val usedEncryptedVault: Boolean,
    val errorMessage: String? = null
)

/**
 * Local API key & settings vault accepting ANY non-blank key (AQ., AIza..., etc.)
 * with zero prefix restrictions.
 *
 * - Strips accidental clipboard whitespace/newlines cleanly
 * - Writes synchronously via commit() to EncryptedSharedPreferences (AES-256-GCM)
 * - Automatically falls back to MODE_PRIVATE SharedPreferences if Android Keystore throws
 *   on any device (e.g., OnePlus / ColorOS Keystore issues) so saving NEVER fails silently
 * - Stores editable Gemini model ID (default: gemini-3.5-flash-lite)
 */
class ApiKeyStore(context: Context) {

    private val appContext = context.applicationContext

    private val fallbackPrefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(FALLBACK_PREFS_FILE, Context.MODE_PRIVATE)
    }

    @Volatile
    private var cachedEncryptedPrefs: SharedPreferences? = null

    private fun getEncryptedPrefsOrNull(): SharedPreferences? {
        cachedEncryptedPrefs?.let { return it }
        return try {
            buildEncryptedPrefs().also { cachedEncryptedPrefs = it }
        } catch (_: Throwable) {
            try {
                appContext.deleteSharedPreferences(ENCRYPTED_PREFS_FILE)
                buildEncryptedPrefs().also { cachedEncryptedPrefs = it }
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun getApiKey(): String? {
        val fromEncrypted = try {
            getEncryptedPrefsOrNull()?.getString(KEY_GEMINI_API, null)
        } catch (_: Throwable) {
            null
        }
        val cleanedEncrypted = cleanKeyInput(fromEncrypted)
        if (cleanedEncrypted.isNotEmpty()) return cleanedEncrypted

        val fromFallback = try {
            fallbackPrefs.getString(KEY_GEMINI_API, null)
        } catch (_: Throwable) {
            null
        }
        val cleanedFallback = cleanKeyInput(fromFallback)
        return cleanedFallback.ifEmpty { null }
    }

    fun hasApiKey(): Boolean = !getApiKey().isNullOrEmpty()

    fun saveApiKey(rawApiKey: String): ApiKeySaveResult {
        val cleaned = cleanKeyInput(rawApiKey)
        if (cleaned.isEmpty()) {
            return ApiKeySaveResult(
                success = false,
                sanitizedKey = null,
                usedEncryptedVault = false,
                errorMessage = "API key cannot be empty"
            )
        }

        try {
            val enc = getEncryptedPrefsOrNull()
            if (enc != null) {
                val committed = enc.edit().putString(KEY_GEMINI_API, cleaned).commit()
                if (committed && cleanKeyInput(enc.getString(KEY_GEMINI_API, null)) == cleaned) {
                    runCatching { fallbackPrefs.edit().remove(KEY_GEMINI_API).commit() }
                    return ApiKeySaveResult(
                        success = true,
                        sanitizedKey = cleaned,
                        usedEncryptedVault = true
                    )
                }
            }
        } catch (_: Throwable) {
            // Fall through to MODE_PRIVATE SharedPreferences fallback
        }

        return try {
            val committed = fallbackPrefs.edit().putString(KEY_GEMINI_API, cleaned).commit()
            if (committed) {
                ApiKeySaveResult(
                    success = true,
                    sanitizedKey = cleaned,
                    usedEncryptedVault = false
                )
            } else {
                ApiKeySaveResult(
                    success = false,
                    sanitizedKey = null,
                    usedEncryptedVault = false,
                    errorMessage = "SharedPreferences commit() returned false"
                )
            }
        } catch (t: Throwable) {
            ApiKeySaveResult(
                success = false,
                sanitizedKey = null,
                usedEncryptedVault = false,
                errorMessage = "${t.javaClass.simpleName}: ${t.localizedMessage ?: "Storage write error"}"
            )
        }
    }

    fun clearApiKey() {
        runCatching { getEncryptedPrefsOrNull()?.edit()?.remove(KEY_GEMINI_API)?.commit() }
        runCatching { fallbackPrefs.edit().remove(KEY_GEMINI_API).commit() }
    }

    fun getModelId(): String {
        val raw = runCatching { fallbackPrefs.getString(KEY_GEMINI_MODEL, null) }.getOrNull()
        return GeminiColoristClient.sanitizeModelId(raw)
    }

    fun saveModelId(rawModelId: String): String {
        val clean = GeminiColoristClient.sanitizeModelId(rawModelId)
        runCatching { fallbackPrefs.edit().putString(KEY_GEMINI_MODEL, clean).commit() }
        return clean
    }

    fun getLanguage(): AppLanguage {
        val tag = runCatching {
            fallbackPrefs.getString(KEY_APP_LANGUAGE, null)
                ?: getEncryptedPrefsOrNull()?.getString(KEY_APP_LANGUAGE, null)
        }.getOrNull().orEmpty()
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
    }

    fun saveLanguage(language: AppLanguage) {
        runCatching { fallbackPrefs.edit().putString(KEY_APP_LANGUAGE, language.tag).commit() }
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            ENCRYPTED_PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val ENCRYPTED_PREFS_FILE = "chroma_pro_secure_vault"
        private const val FALLBACK_PREFS_FILE = "chroma_pro_fallback_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model_id"
        private const val KEY_APP_LANGUAGE = "app_language_tag"

        fun cleanKeyInput(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            return raw.replace(Regex("\\s+"), "")
        }

        fun maskKey(key: String?): String {
            val cleaned = cleanKeyInput(key)
            if (cleaned.isEmpty()) return ""
            if (cleaned.length <= 8) return "••••••••"
            return "${cleaned.take(6)}••••••${cleaned.takeLast(4)}"
        }
    }
}
