package com.chromapro.studio.model

import androidx.media3.common.MimeTypes
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class VideoCodec(val mimeType: String, val label: String) {
    H264(MimeTypes.VIDEO_H264, "H.264 (AVC)"),
    HEVC(MimeTypes.VIDEO_H265, "H.265 (HEVC)")
}

enum class TargetResolution(val maxShortEdge: Int?, val label: String) {
    ORIGINAL(null, "Original"),
    UHD_2160P(2160, "4K (2160p)"),
    FHD_1080P(1080, "1080p"),
    HD_720P(720, "720p"),
    SD_480P(480, "480p")
}

enum class ExportPresetId {
    MASTER_PRO,
    TIKTOK_REELS,
    YOUTUBE_HD,
    WHATSAPP_SMART,
    CUSTOM
}

data class ExportConfig(
    val presetId: ExportPresetId = ExportPresetId.TIKTOK_REELS,
    val resolution: TargetResolution = TargetResolution.FHD_1080P,
    val videoBitrateMbps: Float = 12.0f,
    val codec: VideoCodec = VideoCodec.H264,
    val audioBitrateKbps: Int = 192
) {
    val videoBitrateBps: Int
        get() = (videoBitrateMbps.coerceIn(1.0f, 60.0f) * 1_000_000f).toInt()

    /**
     * Computes the target short-edge pixel height without ever upscaling beyond source dimensions.
     * Returns null when the source resolution should be preserved untouched.
     */
    fun resolveTargetShortEdge(sourceWidth: Int, sourceHeight: Int): Int? {
        val requested = resolution.maxShortEdge ?: return null
        val sourceShortEdge = min(sourceWidth, sourceHeight)
        if (sourceShortEdge <= 0 || sourceShortEdge <= requested) return null
        return requested - (requested % 2)
    }

    /**
     * Computes even (width, height) dimensions respecting both [aspectRatio] framing and
     * [TargetResolution] cap without upscaling.
     * Returns null when source dimensions and aspect ratio should be preserved untouched.
     */
    fun resolveTargetDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        aspectRatio: AspectRatioOption = AspectRatioOption.ORIGINAL
    ): Pair<Int, Int>? {
        val safeW = sourceWidth.coerceAtLeast(2)
        val safeH = sourceHeight.coerceAtLeast(2)
        val targetRatio = aspectRatio.ratio

        if (targetRatio == null) {
            val targetShort = resolveTargetShortEdge(safeW, safeH) ?: return null
            val sourceShort = min(safeW, safeH).toDouble()
            val scale = targetShort.toDouble() / sourceShort
            val targetW = ((safeW * scale).roundToInt() and 0x7FFFFFFE).coerceAtLeast(2)
            val targetH = ((safeH * scale).roundToInt() and 0x7FFFFFFE).coerceAtLeast(2)
            return targetW to targetH
        }

        // Compute cropped source dimensions matching the requested aspect ratio
        val srcRatio = safeW.toFloat() / safeH.toFloat()
        val croppedW: Float
        val croppedH: Float
        if (srcRatio > targetRatio) {
            croppedH = safeH.toFloat()
            croppedW = croppedH * targetRatio
        } else {
            croppedW = safeW.toFloat()
            croppedH = croppedW / targetRatio
        }

        val croppedShort = min(croppedW, croppedH)
        val capShort = resolution.maxShortEdge?.toFloat()
        val finalShort = if (capShort != null && croppedShort > capShort) capShort else croppedShort
        val scale = if (croppedShort > 0f) finalShort / croppedShort else 1f

        val outW = ((croppedW * scale).roundToInt() and 0x7FFFFFFE).coerceAtLeast(2)
        val outH = ((croppedH * scale).roundToInt() and 0x7FFFFFFE).coerceAtLeast(2)
        return outW to outH
    }

    /**
     * Estimates final MP4 size in bytes from duration, video bitrate, and audio bitrate.
     */
    fun estimateOutputSizeBytes(durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        val durationSeconds = durationMs / 1000.0
        val totalBitsPerSecond = videoBitrateBps.toDouble() + (audioBitrateKbps * 1000.0)
        return ((totalBitsPerSecond / 8.0) * durationSeconds * 1.03).roundToLong()
    }

    companion object {
        fun forPreset(
            presetId: ExportPresetId,
            sourceBitrateBps: Long = 18_000_000L
        ): ExportConfig = when (presetId) {
            ExportPresetId.MASTER_PRO -> {
                val targetMbps = ((sourceBitrateBps / 1_000_000f).coerceIn(14f, 35f))
                ExportConfig(
                    presetId = ExportPresetId.MASTER_PRO,
                    resolution = TargetResolution.ORIGINAL,
                    videoBitrateMbps = targetMbps,
                    codec = VideoCodec.HEVC,
                    audioBitrateKbps = 256
                )
            }
            ExportPresetId.TIKTOK_REELS -> ExportConfig(
                presetId = ExportPresetId.TIKTOK_REELS,
                resolution = TargetResolution.FHD_1080P,
                videoBitrateMbps = 12.0f,
                codec = VideoCodec.H264,
                audioBitrateKbps = 192
            )
            ExportPresetId.YOUTUBE_HD -> ExportConfig(
                presetId = ExportPresetId.YOUTUBE_HD,
                resolution = TargetResolution.FHD_1080P,
                videoBitrateMbps = 16.0f,
                codec = VideoCodec.H264,
                audioBitrateKbps = 256
            )
            ExportPresetId.WHATSAPP_SMART -> ExportConfig(
                presetId = ExportPresetId.WHATSAPP_SMART,
                resolution = TargetResolution.HD_720P,
                videoBitrateMbps = 3.5f,
                codec = VideoCodec.H264,
                audioBitrateKbps = 128
            )
            ExportPresetId.CUSTOM -> ExportConfig(
                presetId = ExportPresetId.CUSTOM,
                resolution = TargetResolution.FHD_1080P,
                videoBitrateMbps = 10.0f,
                codec = VideoCodec.H264,
                audioBitrateKbps = 192
            )
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
                mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
                else -> String.format(java.util.Locale.US, "%.0f KB", kb)
            }
        }
    }
}
