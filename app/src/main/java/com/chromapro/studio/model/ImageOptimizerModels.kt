package com.chromapro.studio.model

import android.graphics.Bitmap
import android.net.Uri
import kotlin.math.roundToInt

enum class ImageOutputFormat(
    val mimeType: String,
    val extension: String,
    val label: String,
    val supportsQuality: Boolean
) {
    WEBP_LOSSY("image/webp", "webp", "WebP", true),
    WEBP_LOSSLESS("image/webp", "webp", "WebP Lossless", false),
    JPEG("image/jpeg", "jpg", "JPEG", true),
    HEIF("image/heic", "heic", "HEIF / HEIC", true),
    PNG("image/png", "png", "PNG", false)
}

enum class ImageCompressionMode {
    QUALITY_SLIDER,
    TARGET_SIZE_KB
}

enum class ImageMaxResolution(val maxEdgePx: Int?, val label: String) {
    ORIGINAL(null, "Original"),
    UHD_4K(3840, "4K (3840px)"),
    QHD_2K(2048, "2K (2048px)"),
    FHD_1080(1080, "1080px"),
    CUSTOM(1600, "Custom")
}

data class ImageEnhanceSettings(
    val clarity: Float = 0.22f,              // 0.0 .. 1.0 (Adaptive Clarity / Unsharp Mask)
    val denoise: Float = 0.10f,              // 0.0 .. 1.0 (Light Denoise / Smoothing)
    val autoBalance: Boolean = false,        // Local histogram exposure & contrast tune-up
    val autoBalanceIntensity: Float = 0.65f, // 0.0 .. 1.0
    val exposure: Float = 0.0f,              // -1.5 .. +1.5 EV
    val contrast: Float = 1.0f,              //  0.6 ..  1.5
    val saturation: Float = 1.0f,            //  0.0 ..  1.8
    val warmth: Float = 0.0f,                // -1.0 .. +1.0
    val sharpness: Float = 0.0f,             //  0.0 ..  1.0
    val skinToneProtect: Boolean = true,
    val reasoning: String = ""
) {
    fun isNeutral(eps: Float = 0.005f): Boolean {
        return !autoBalance &&
            clarity < eps &&
            denoise < eps &&
            kotlin.math.abs(exposure) < eps &&
            kotlin.math.abs(contrast - 1.0f) < eps &&
            kotlin.math.abs(saturation - 1.0f) < eps &&
            kotlin.math.abs(warmth) < eps &&
            sharpness < eps
    }

    fun sanitized(): ImageEnhanceSettings = copy(
        clarity = clarity.coerceIn(0f, 1f),
        denoise = denoise.coerceIn(0f, 1f),
        autoBalanceIntensity = autoBalanceIntensity.coerceIn(0f, 1f),
        exposure = exposure.coerceIn(-1.5f, 1.5f),
        contrast = contrast.coerceIn(0.6f, 1.5f),
        saturation = saturation.coerceIn(0.0f, 1.8f),
        warmth = warmth.coerceIn(-1.0f, 1.0f),
        sharpness = sharpness.coerceIn(0f, 1f)
    )
}

data class ImageOptimizeConfig(
    val format: ImageOutputFormat = ImageOutputFormat.WEBP_LOSSY,
    val compressionMode: ImageCompressionMode = ImageCompressionMode.QUALITY_SLIDER,
    val qualityPercent: Int = 82,
    val targetMaxSizeKb: Int = 500,
    val maxResolution: ImageMaxResolution = ImageMaxResolution.ORIGINAL,
    val customMaxEdgePx: Int = 1920,
    val stripMetadata: Boolean = true,
    val enhance: ImageEnhanceSettings = ImageEnhanceSettings()
) {
    fun resolvedMaxEdgePx(): Int? = when (maxResolution) {
        ImageMaxResolution.ORIGINAL -> null
        ImageMaxResolution.CUSTOM -> customMaxEdgePx.coerceIn(320, 6000)
        else -> maxResolution.maxEdgePx
    }
}

data class SelectedImageItem(
    val uri: Uri,
    val displayName: String,
    val originalSizeBytes: Long,
    val width: Int,
    val height: Int
)

data class ImagePreviewComparison(
    val sourceUri: Uri,
    val originalBitmap: Bitmap,
    val compressedBitmap: Bitmap,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val originalWidth: Int,
    val originalHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val actualFormat: ImageOutputFormat,
    val usedQuality: Int,
    val fallbackNote: String? = null
) {
    val savingsPercent: Int
        get() {
            if (originalSizeBytes <= 0L || compressedSizeBytes <= 0L) return 0
            return (((originalSizeBytes - compressedSizeBytes).toDouble() / originalSizeBytes.toDouble()) * 100.0)
                .roundToInt()
        }
}

data class ImageExportOutcome(
    val savedUri: Uri,
    val displayName: String,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val outputWidth: Int,
    val outputHeight: Int,
    val actualFormat: ImageOutputFormat,
    val usedQuality: Int,
    val fallbackNote: String? = null
)
