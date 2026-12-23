package com.chromapro.studio.security

import android.content.Context
import com.chromapro.studio.model.ColorGradingParams
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class CustomUserPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val params: ColorGradingParams,
    val lutPresetId: String = "NONE",
    val lutIntensity: Float = 0.75f,
    val aspectRatioId: String = "ORIGINAL",
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Local JSON store for user-created reusable color grading presets.
 */
class CustomPresetStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadAll(): List<CustomUserPreset> {
        val raw = prefs.getString(KEY_PRESETS_JSON, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<CustomUserPreset>>(raw)
        }.getOrDefault(emptyList())
    }

    fun savePreset(preset: CustomUserPreset): List<CustomUserPreset> {
        val cleanName = preset.name.trim().take(32).ifEmpty { "My Look" }
        val existing = loadAll().filterNot { it.id == preset.id }
        val updated = listOf(preset.copy(name = cleanName)) + existing
        persist(updated.take(MAX_PRESETS))
        return loadAll()
    }

    fun deletePreset(id: String): List<CustomUserPreset> {
        val updated = loadAll().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    private fun persist(presets: List<CustomUserPreset>) {
        prefs.edit().putString(KEY_PRESETS_JSON, json.encodeToString(presets)).apply()
    }

    companion object {
        private const val PREFS_NAME = "chroma_pro_user_presets"
        private const val KEY_PRESETS_JSON = "saved_presets_v1"
        private const val MAX_PRESETS = 24
    }
}
