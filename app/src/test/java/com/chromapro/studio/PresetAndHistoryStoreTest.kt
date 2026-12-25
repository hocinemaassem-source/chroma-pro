package com.chromapro.studio

import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.security.CustomPresetStore
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.ExportHistoryEntry
import com.chromapro.studio.security.ExportHistoryStore
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.security.PresetKind
import org.junit.Assert.assertEquals
import org.junit.Test

class PresetAndHistoryStoreTest {

    @Test
    fun serializesAndDeserializesVideoAndImagePresets() {
        val videoPreset = CustomUserPreset(
            id = "p-video",
            name = "Desert Cinema",
            kind = PresetKind.VIDEO,
            params = ColorGradingParams(exposure = 0.25f, contrast = 1.15f, warmth = 0.20f),
            lutPresetId = "CINEMA_TEAL_ORANGE",
            lutIntensity = 0.80f,
            aspectRatioId = "REELS_9_16"
        )
        val imagePreset = CustomUserPreset(
            id = "p-image",
            name = "Crisp Product",
            kind = PresetKind.IMAGE,
            params = ColorGradingParams(contrast = 1.10f, saturation = 1.08f),
            imageClarity = 0.45f,
            imageDenoise = 0.15f,
            imageAutoBalance = true,
            imageAutoBalanceIntensity = 0.70f
        )

        val rawJson = CustomPresetStore.serializePresets(listOf(videoPreset, imagePreset))
        val restored = CustomPresetStore.deserializePresets(rawJson)

        assertEquals(2, restored.size)
        assertEquals(PresetKind.VIDEO, restored[0].kind)
        assertEquals("Desert Cinema", restored[0].name)
        assertEquals(0.25f, restored[0].params.exposure, 0.001f)
        assertEquals(PresetKind.IMAGE, restored[1].kind)
        assertEquals(0.45f, restored[1].imageClarity, 0.001f)
        assertEquals(true, restored[1].imageAutoBalance)
    }

    @Test
    fun legacyV1PresetJsonDeserializesSafelyAsVideoPreset() {
        val v1Json = """
            [
              {
                "id": "legacy-1",
                "name": "Old Look",
                "params": {"exposure": 0.1, "contrast": 1.12},
                "lutPresetId": "WARM_FILM",
                "lutIntensity": 0.65,
                "aspectRatioId": "ORIGINAL"
              }
            ]
        """.trimIndent()

        val restored = CustomPresetStore.deserializePresets(v1Json)
        assertEquals(1, restored.size)
        assertEquals(PresetKind.VIDEO, restored[0].kind)
        assertEquals("Old Look", restored[0].name)
        assertEquals("WARM_FILM", restored[0].lutPresetId)
    }

    @Test
    fun exportHistoryRoundTripAndSavingsCalculation() {
        val entry = ExportHistoryEntry(
            id = "h-1",
            uriString = "content://media/external/images/media/42",
            displayName = "HCONVERTER_photo_20261225.webp",
            mediaType = ExportMediaType.IMAGE,
            mimeType = "image/webp",
            originalSizeBytes = 5_000_000L,
            outputSizeBytes = 1_250_000L,
            resolutionLabel = "4000x3000",
            formatLabel = "WebP"
        )

        assertEquals(75, entry.savingsPercent())

        val json = ExportHistoryStore.serialize(listOf(entry))
        val restored = ExportHistoryStore.deserialize(json)
        assertEquals(1, restored.size)
        assertEquals("HCONVERTER_photo_20261225.webp", restored[0].displayName)
        assertEquals(75, restored[0].savingsPercent())
    }
}
