package com.chromapro.studio

import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPresetTest {

    @Test
    fun neverUpscalesBelowRequestedResolution() {
        val fhdPreset = ExportConfig.forPreset(ExportPresetId.TIKTOK_REELS)
        assertEquals(TargetResolution.FHD_1080P, fhdPreset.resolution)

        assertEquals(1080, fhdPreset.resolveTargetShortEdge(2160, 3840))
        assertEquals(1080 to 1920, fhdPreset.resolveTargetDimensions(2160, 3840))
        assertEquals(1920 to 1080, fhdPreset.resolveTargetDimensions(3840, 2160))

        assertNull(fhdPreset.resolveTargetShortEdge(1280, 720))
        assertNull(fhdPreset.resolveTargetDimensions(1280, 720))
        assertNull(fhdPreset.resolveTargetShortEdge(1920, 1080))
    }

    @Test
    fun aspectRatioFramingProducesEvenDimensionsWithoutUpscaling() {
        val fhdPreset = ExportConfig.forPreset(ExportPresetId.TIKTOK_REELS)

        // 16:9 1920x1080 cropped to 9:16 Reels -> height=1080, width=606 (even)
        val reels = fhdPreset.resolveTargetDimensions(1920, 1080, AspectRatioOption.REELS_9_16)
        assertNotNull(reels)
        assertEquals(0, reels!!.first % 2)
        assertEquals(0, reels.second % 2)
        assertTrue(reels.first < reels.second)

        // 16:9 1920x1080 cropped to 1:1 Square -> 1080x1080
        val square = fhdPreset.resolveTargetDimensions(1920, 1080, AspectRatioOption.SQUARE_1_1)
        assertEquals(1080 to 1080, square)

        // 4K 3840x2160 cropped to 1:1 with 720p WhatsApp cap -> 720x720
        val waSquare = ExportConfig.forPreset(ExportPresetId.WHATSAPP_SMART)
            .resolveTargetDimensions(3840, 2160, AspectRatioOption.SQUARE_1_1)
        assertEquals(720 to 720, waSquare)

        // 4K 3840x2160 cropped to 4:5 Instagram Portrait with 1080p cap -> 1080x1350 (even)
        val portrait45 = fhdPreset.resolveTargetDimensions(3840, 2160, AspectRatioOption.PORTRAIT_4_5)
        assertNotNull(portrait45)
        assertEquals(0, portrait45!!.first % 2)
        assertEquals(0, portrait45.second % 2)
        assertEquals(1080, portrait45.first)
        assertEquals(1350, portrait45.second)
    }

    @Test
    fun trimRangeComputesEffectiveClipDuration() {
        val full = com.chromapro.studio.model.VideoTrimRange(0L, 10_000L)
        assertEquals(false, full.hasActiveTrim(10_000L))
        assertEquals(10_000L, full.effectiveDurationMs(10_000L))

        val trimmed = com.chromapro.studio.model.VideoTrimRange(2_000L, 7_500L)
        assertTrue(trimmed.hasActiveTrim(10_000L))
        assertEquals(5_500L, trimmed.effectiveDurationMs(10_000L))
    }

    @Test
    fun whatsappSmartPresetIsCompact720pH264() {
        val wa = ExportConfig.forPreset(ExportPresetId.WHATSAPP_SMART)
        assertEquals(TargetResolution.HD_720P, wa.resolution)
        assertEquals(VideoCodec.H264, wa.codec)
        assertEquals(3.5f, wa.videoBitrateMbps, 0.01f)

        val estimated = wa.estimateOutputSizeBytes(60_000L)
        assertTrue("Expected 25-32 MB, got $estimated", estimated in 25_000_000L..32_000_000L)
    }

    @Test
    fun formatBytesProducesHumanReadableUnits() {
        assertEquals("512 KB", ExportConfig.formatBytes(512 * 1024L))
        assertEquals("10.0 MB", ExportConfig.formatBytes(10 * 1024 * 1024L))
        assertEquals("1.50 GB", ExportConfig.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }
}
