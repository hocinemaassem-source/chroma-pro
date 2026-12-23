package com.chromapro.studio

import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPresetTest {

    @Test
    fun neverUpscalesBelowRequestedResolution() {
        val fhdPreset = ExportConfig.forPreset(ExportPresetId.TIKTOK_REELS)
        assertEquals(TargetResolution.FHD_1080P, fhdPreset.resolution)

        // 4K vertical video (2160x3840) downscales short edge to 1080 -> 1080x1920
        assertEquals(1080, fhdPreset.resolveTargetShortEdge(2160, 3840))
        assertEquals(1080 to 1920, fhdPreset.resolveTargetDimensions(2160, 3840))

        // 4K horizontal video (3840x2160) downscales -> 1920x1080
        assertEquals(1920 to 1080, fhdPreset.resolveTargetDimensions(3840, 2160))

        // 720p source should NOT be upscaled to 1080p -> returns null (preserve source)
        assertNull(fhdPreset.resolveTargetShortEdge(1280, 720))
        assertNull(fhdPreset.resolveTargetDimensions(1280, 720))

        // 1080p source already at 1080 -> returns null
        assertNull(fhdPreset.resolveTargetShortEdge(1920, 1080))
    }

    @Test
    fun whatsappSmartPresetIsCompact720pH264() {
        val wa = ExportConfig.forPreset(ExportPresetId.WHATSAPP_SMART)
        assertEquals(TargetResolution.HD_720P, wa.resolution)
        assertEquals(VideoCodec.H264, wa.codec)
        assertEquals(3.5f, wa.videoBitrateMbps, 0.01f)

        // 60 seconds at ~3.628 Mbps ≈ 28 MB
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
