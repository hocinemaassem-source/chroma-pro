package com.chromapro.studio.security

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.roundToInt

@Serializable
enum class ExportMediaType {
    VIDEO,
    AUDIO,
    IMAGE
}

@Serializable
data class ExportHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val mediaType: ExportMediaType,
    val mimeType: String,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val resolutionLabel: String = "",
    val formatLabel: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    /**
     * Positive value indicates space saved (e.g. 64 means 64% smaller than original).
     * Negative value indicates size grew; 0 when original size is unknown.
     */
    fun savingsPercent(): Int {
        if (originalSizeBytes <= 0L || outputSizeBytes <= 0L) return 0
        val diff = originalSizeBytes - outputSizeBytes
        return ((diff.toDouble() / originalSizeBytes.toDouble()) * 100.0).roundToInt()
    }
}

/**
 * Local JSON persistence for the History tab (recent Video, Audio, and Image exports).
 */
class ExportHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<ExportHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return deserialize(raw)
    }

    fun addEntry(entry: ExportHistoryEntry): List<ExportHistoryEntry> {
        val existing = loadAll().filterNot { it.id == entry.id }
        val updated = (listOf(entry) + existing).take(MAX_HISTORY)
        persist(updated)
        return updated
    }

    fun deleteEntry(id: String): List<ExportHistoryEntry> {
        val updated = loadAll().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun clearAll(): List<ExportHistoryEntry> {
        prefs.edit().remove(KEY_HISTORY_JSON).commit()
        return emptyList()
    }

    private fun persist(entries: List<ExportHistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY_JSON, serialize(entries)).commit()
    }

    companion object {
        private const val PREFS_NAME = "h_converter_export_history"
        private const val KEY_HISTORY_JSON = "history_entries_v1"
        private const val MAX_HISTORY = 80

        val json: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun serialize(entries: List<ExportHistoryEntry>): String = json.encodeToString(entries)

        fun deserialize(raw: String): List<ExportHistoryEntry> {
            return runCatching { json.decodeFromString<List<ExportHistoryEntry>>(raw) }
                .getOrDefault(emptyList())
        }
    }
}
