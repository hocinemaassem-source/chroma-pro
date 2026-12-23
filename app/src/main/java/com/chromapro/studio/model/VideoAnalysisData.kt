package com.chromapro.studio.model

/**
 * Technical metadata extracted locally from the user's video via MediaMetadataRetriever & MediaExtractor.
 */
data class VideoMetadata(
    val displayName: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val durationMs: Long,
    val frameRate: Float,
    val bitrateBps: Long,
    val fileSizeBytes: Long,
    val isHdr: Boolean,
    val colorTransferName: String,
    val averageLuma: Float,
    val shadowClippedFraction: Float,
    val highlightClippedFraction: Float
) {
    val displayWidth: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width

    val displayHeight: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height

    val resolutionLabel: String
        get() = "${displayWidth}x${displayHeight}"
}

/**
 * A single downscaled keyframe (< 100 KB, max 720p) extracted locally for hybrid Gemini AI analysis.
 */
data class ExtractedKeyframe(
    val timestampUs: Long,
    val width: Int,
    val height: Int,
    val jpegBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExtractedKeyframe) return false
        return timestampUs == other.timestampUs &&
            width == other.width &&
            height == other.height &&
            jpegBytes.contentEquals(other.jpegBytes)
    }

    override fun hashCode(): Int {
        var result = timestampUs.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + jpegBytes.contentHashCode()
        return result
    }
}

/**
 * Aggregated luminance & chromaticity distribution computed locally across extracted keyframes.
 * Powers both Gemini metadata context and the Offline Histogram Auto-Enhancement Engine.
 */
data class HistogramStats(
    val lumaHistogram: IntArray, // 256 bins
    val totalPixels: Long,
    val meanLuma: Float,         // 0.0 .. 1.0
    val lumaP05: Float,          // 5th percentile luma (0.0 .. 1.0)
    val lumaP50: Float,          // median luma (0.0 .. 1.0)
    val lumaP95: Float,          // 95th percentile luma (0.0 .. 1.0)
    val shadowClipFraction: Float,
    val highlightClipFraction: Float,
    val meanRed: Float,          // 0.0 .. 1.0
    val meanGreen: Float,        // 0.0 .. 1.0
    val meanBlue: Float,         // 0.0 .. 1.0
    val meanSaturation: Float,   // 0.0 .. 1.0
    val skinPixelFraction: Float // 0.0 .. 1.0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramStats) return false
        return lumaHistogram.contentEquals(other.lumaHistogram) &&
            totalPixels == other.totalPixels &&
            meanLuma == other.meanLuma &&
            lumaP05 == other.lumaP05 &&
            lumaP50 == other.lumaP50 &&
            lumaP95 == other.lumaP95 &&
            shadowClipFraction == other.shadowClipFraction &&
            highlightClipFraction == other.highlightClipFraction &&
            meanRed == other.meanRed &&
            meanGreen == other.meanGreen &&
            meanBlue == other.meanBlue &&
            meanSaturation == other.meanSaturation &&
            skinPixelFraction == other.skinPixelFraction
    }

    override fun hashCode(): Int {
        var result = lumaHistogram.contentHashCode()
        result = 31 * result + totalPixels.hashCode()
        result = 31 * result + meanLuma.hashCode()
        return result
    }
}

data class VideoAnalysisResult(
    val metadata: VideoMetadata,
    val keyframes: List<ExtractedKeyframe>,
    val histogramStats: HistogramStats
)
