package com.chromapro.studio.security

import android.content.Context
import com.chromapro.studio.model.ColorGradingParams
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
enum class PresetKind {
    VIDEO,
    IMAGE
}

@Serializable
data class CustomUserPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: PresetKind = PresetKind.VIDEO,
    val params: ColorGradingParams = ColorGradingParams.Neutral,
    val lutPresetId: String = "NONE",
    val lutIntensity: Float = 0.75f,
    val aspectRatioId: String = "ORIGINAL",
    // Image enhancement preset fields (defaults preserve backward compatibility with v1.x presets)
    val imageClarity: Float = 0.25f,
    val imageDenoise: Float = 0.12f,
    val imageAutoBalance: Boolean = false,
    val imageAutoBalanceIntensity: Float = 0.65f,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Local JSON store for user-created reusable Video and Image presets.
 * Preserves existing v1.0 presets seamlessly across app updates.
 */
class CustomPresetStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<CustomUserPreset> {
        val raw = prefs.getString(KEY_PRESETS_JSON, null) ?: return emptyList()
        return deserializePresets(raw)
    }

    fun loadByKind(kind: PresetKind): List<CustomUserPreset> = loadAll().filter { it.kind == kind }

    fun savePreset(preset: CustomUserPreset): List<CustomUserPreset> {
        val cleanName = preset.name.trim().take(32).ifEmpty { "My Look" }
        val existing = loadAll().filterNot { it.id == preset.id }
        val updated = (listOf(preset.copy(name = cleanName)) + existing).take(MAX_PRESETS)
        persist(updated)
        return updated
    }

    fun deletePreset(id: String): List<CustomUserPreset> {
        val updated = loadAll().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    private fun persist(presets: List<CustomUserPreset>) {
        prefs.edit().putString(KEY_PRESETS_JSON, serializePresets(presets)).commit()
    }

    companion object {
        private const val PREFS_NAME = "chroma_pro_user_presets"
        private const val KEY_PRESETS_JSON = "saved_presets_v1"
        private const val MAX_PRESETS = 36

        val json: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }

        fun serializePresets(presets: List<CustomUserPreset>): String = json.encodeToString(presets)

        fun deserializePresets(rawJson: String): List<CustomUserPreset> {
            return runCatching {
                json.decodeFromString<List<CustomUserPreset>>(rawJson)
            }.getOrDefault(emptyList())
        }
    }
}
