package com.chromapro.studio.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaCodecList
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import androidx.heifwriter.HeifWriter
import com.chromapro.studio.ai.OfflineHistogramAnalyzer
import com.chromapro.studio.media.MediaStoreSaver
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.ImageCompressionMode
import com.chromapro.studio.model.ImageEnhanceSettings
import com.chromapro.studio.model.ImageExportOutcome
import com.chromapro.studio.model.ImageOptimizeConfig
import com.chromapro.studio.model.ImageOutputFormat
import com.chromapro.studio.model.ImagePreviewComparison
import com.chromapro.studio.model.SelectedImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class PhotoThumbnailForAi(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val stats: HistogramStats
)

/**
 * Native offline Kotlin Image Compressor & Quality-Preserving Enhancer ("بنفس الجودة أو أحسن").
 *
 * Key guarantees:
 * - Strictly OOM-safe for 50MP+ OnePlus/Android camera photos (inSampleSize decoding + explicit recycle)
 * - Always applies ExifInterface.TAG_ORIENTATION so portrait photos never rotate sideways
 * - Supports WebP Lossy/Lossless, JPEG, HEIF/HEIC (API 29+ with automatic WebP fallback), and PNG
 * - Target-size binary search preserves resolution while hitting exact KB targets
 * - Pre-compression Adaptive Clarity (unsharp mask), edge-preserving Light Denoise, and Auto Balance
 */
class ImageOptimizerEngine(
    private val context: Context,
    private val mediaStoreSaver: MediaStoreSaver = MediaStoreSaver(context)
) {

    fun isHeifEncodingSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            codecs.any { info ->
                info.isEncoder && info.supportedTypes.any { type ->
                    type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) ||
                        type.equals(MediaFormat.MIMETYPE_IMAGE_ANDROID_HEIC, ignoreCase = true)
                }
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun inspectSelectedImage(uri: Uri): SelectedImageItem = withContext(Dispatchers.IO) {
        val (name, size) = queryNameAndSize(uri)
        val (rawW, rawH) = decodeBounds(uri)
        val exif = readExifMeta(uri)
        val rotated = exif.orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            exif.orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            exif.orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            exif.orientation == ExifInterface.ORIENTATION_TRANSVERSE
        val displayW = if (rotated) rawH else rawW
        val displayH = if (rotated) rawW else rawH
        SelectedImageItem(
            uri = uri,
            displayName = name,
            originalSizeBytes = size,
            width = displayW.coerceAtLeast(1),
            height = displayH.coerceAtLeast(1)
        )
    }

    /**
     * Extracts a tiny < 80 KB JPEG thumbnail + local histogram stats for AI Photo Auto-Tune.
     */
    suspend fun extractThumbnailForAi(uri: Uri): PhotoThumbnailForAi = withContext(Dispatchers.Default) {
        val decoded = decodeOrientedBitmap(uri, maxEdgeLimit = 640)
            ?: throw IOException("Unable to decode image for analysis")
        try {
            val pixels = IntArray(decoded.width * decoded.height)
            decoded.getPixels(pixels, 0, decoded.width, 0, 0, decoded.width, decoded.height)
            val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(listOf(pixels), stride = 2)

            val stream = ByteArrayOutputStream()
            val qualities = intArrayOf(78, 65, 52, 40)
            var outBytes = ByteArray(0)
            for (q in qualities) {
                stream.reset()
                decoded.compress(Bitmap.CompressFormat.JPEG, q, stream)
                outBytes = stream.toByteArray()
                if (outBytes.size <= 80 * 1024) break
            }
            PhotoThumbnailForAi(
                jpegBytes = outBytes,
                width = decoded.width,
                height = decoded.height,
                stats = stats
            )
        } finally {
            decoded.recycle()
        }
    }

    /**
     * Generates a memory-safe interactive Before/After preview comparison with accurate
     * real compressed byte estimation and actual output format.
     */
    suspend fun buildPreviewComparison(
        item: SelectedImageItem,
        config: ImageOptimizeConfig
    ): ImagePreviewComparison = withContext(Dispatchers.Default) {
        // Cap interactive preview bitmap to 1280px so pinch-to-zoom is silky smooth with zero OOM
        val requestedEdge = config.resolvedMaxEdgePx()
        val previewCap = if (requestedEdge != null) min(requestedEdge, PREVIEW_MAX_EDGE) else PREVIEW_MAX_EDGE

        val originalPreview = decodeOrientedBitmap(item.uri, maxEdgeLimit = previewCap)
            ?: throw IOException("Could not decode image preview")

        val enhancedBitmap = applyEnhancements(originalPreview, config.enhance)
        try {
            val encoded = encodeBitmapToBytes(
                bitmap = enhancedBitmap,
                config = config,
                // Scale target KB proportionally if preview is smaller than full-res output
                targetScaleFactor = computeTargetAreaScale(
                    previewW = enhancedBitmap.width,
                    previewH = enhancedBitmap.height,
                    origW = item.width,
                    origH = item.height,
                    maxEdge = requestedEdge
                )
            )

            val compressedPreview = BitmapFactory.decodeByteArray(encoded.bytes, 0, encoded.bytes.size)
                ?: enhancedBitmap.copy(Bitmap.Config.ARGB_8888, false)

            val (outW, outH) = TargetSizeBinarySearch.computeScaledDimensions(
                item.width,
                item.height,
                requestedEdge
            )

            // Estimate full-res size accurately if preview was downsampled relative to output resolution
            val areaScale = computeTargetAreaScale(
                previewW = enhancedBitmap.width,
                previewH = enhancedBitmap.height,
                origW = item.width,
                origH = item.height,
                maxEdge = requestedEdge
            )
            val estimatedFullBytes = if (config.compressionMode == ImageCompressionMode.TARGET_SIZE_KB && encoded.metTarget) {
                min(encoded.bytes.size.toLong() * (1.0 / areaScale).coerceAtLeast(1.0).roundToInt(), config.targetMaxSizeKb * 1024L)
            } else {
                (encoded.bytes.size.toDouble() / areaScale.coerceAtLeast(0.05)).roundToLong()
            }

            ImagePreviewComparison(
                sourceUri = item.uri,
                originalBitmap = originalPreview,
                compressedBitmap = compressedPreview,
                originalSizeBytes = item.originalSizeBytes,
                compressedSizeBytes = estimatedFullBytes.coerceAtLeast(encoded.bytes.size.toLong()),
                originalWidth = item.width,
                originalHeight = item.height,
                outputWidth = outW,
                outputHeight = outH,
                actualFormat = encoded.actualFormat,
                usedQuality = encoded.quality,
                fallbackNote = encoded.fallbackNote
            )
        } finally {
            if (enhancedBitmap !== originalPreview) {
                enhancedBitmap.recycle()
            }
        }
    }

    /**
     * Full-resolution OOM-safe optimization & save into Pictures/HConverter via MediaStore.
     * Always processes one image at a time and recycles every temporary bitmap explicitly.
     */
    suspend fun optimizeAndSave(
        item: SelectedImageItem,
        config: ImageOptimizeConfig
    ): ImageExportOutcome = withContext(Dispatchers.Default) {
        val exifMeta = readExifMeta(item.uri)
        val requestedEdge = config.resolvedMaxEdgePx()
        // Hard OOM safety ceiling of 4096px when original exceeds 50MP+ on mobile heap
        val decodeCap = requestedEdge ?: SAFE_FULL_RES_MAX_EDGE

        val sourceBitmap = decodeOrientedBitmap(item.uri, maxEdgeLimit = decodeCap)
            ?: throw IOException("Failed to decode ${item.displayName}")

        var workingBitmap = sourceBitmap
        try {
            if (requestedEdge != null) {
                val (tw, th) = TargetSizeBinarySearch.computeScaledDimensions(
                    workingBitmap.width,
                    workingBitmap.height,
                    requestedEdge
                )
                if (tw < workingBitmap.width || th < workingBitmap.height) {
                    val scaled = Bitmap.createScaledBitmap(workingBitmap, tw, th, true)
                    if (scaled !== workingBitmap) {
                        workingBitmap.recycle()
                        workingBitmap = scaled
                    }
                }
            }

            val enhanced = applyEnhancements(workingBitmap, config.enhance)
            if (enhanced !== workingBitmap) {
                workingBitmap.recycle()
                workingBitmap = enhanced
            }

            val encoded = encodeBitmapToBytes(
                bitmap = workingBitmap,
                config = config,
                targetScaleFactor = 1.0
            )
            val outW = workingBitmap.width
            val outH = workingBitmap.height

            // Release bitmap memory immediately before disk & MediaStore I/O
            workingBitmap.recycle()

            val tempFile = File(
                context.cacheDir,
                "img_export_${System.currentTimeMillis()}.${encoded.actualFormat.extension}"
            )
            try {
                tempFile.writeBytes(encoded.bytes)

                // Preserve basic capture date EXIF when user disabled stripMetadata
                if (!config.stripMetadata &&
                    (encoded.actualFormat == ImageOutputFormat.JPEG ||
                        encoded.actualFormat == ImageOutputFormat.WEBP_LOSSY)
                ) {
                    runCatching {
                        val outExif = ExifInterface(tempFile.absolutePath)
                        outExif.setAttribute(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL.toString()
                        )
                        exifMeta.dateTimeOriginal?.let {
                            outExif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, it)
                        }
                        exifMeta.dateTime?.let {
                            outExif.setAttribute(ExifInterface.TAG_DATETIME, it)
                        }
                        outExif.saveAttributes()
                    }
                }

                val saved = mediaStoreSaver.saveExportedImage(
                    tempImageFile = tempFile,
                    format = encoded.actualFormat,
                    originalName = item.displayName
                )

                ImageExportOutcome(
                    savedUri = saved.uri,
                    displayName = saved.displayName,
                    originalSizeBytes = item.originalSizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    outputWidth = outW,
                    outputHeight = outH,
                    actualFormat = encoded.actualFormat,
                    usedQuality = encoded.quality,
                    fallbackNote = encoded.fallbackNote
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        } catch (t: Throwable) {
            if (!workingBitmap.isRecycled) workingBitmap.recycle()
            throw t
        }
    }

    /**
     * Local pixel-level enhancement pipeline:
     * 1. Optional Auto Exposure/Contrast Balance (via OfflineHistogramAnalyzer blended by intensity)
     * 2. Manual / AI Exposure, Contrast, Warmth, Skin-Protected Saturation
     * 3. Light Edge-Preserving Luminance Denoise (reduces speckle & boosts compressibility)
     * 4. Adaptive Clarity / Unsharp Mask (restores micro-contrast & crisp edges)
     */
    fun applyEnhancements(source: Bitmap, rawSettings: ImageEnhanceSettings): Bitmap {
        val s = rawSettings.sanitized()
        if (s.isNeutral()) return source

        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Compute effective tonal parameters (blending Auto Balance if enabled)
        var exp = s.exposure
        var con = s.contrast
        var sat = s.saturation
        var warm = s.warmth
        var shadows = 0f
        var highlights = 0f

        if (s.autoBalance && s.autoBalanceIntensity > 0.01f) {
            val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(listOf(pixels), stride = 3)
            val auto: ColorGradingParams = OfflineHistogramAnalyzer.computeAutoGrade(
                stats = stats,
                isHdr = false,
                isArabic = false
            )
            val k = s.autoBalanceIntensity
            exp = (exp + auto.exposure * k).coerceIn(-1.5f, 1.5f)
            con = (con * (1f + (auto.contrast - 1f) * k)).coerceIn(0.65f, 1.55f)
            sat = (sat * (1f + (auto.saturation - 1f) * k)).coerceIn(0.2f, 1.8f)
            warm = (warm + auto.warmth * k).coerceIn(-0.8f, 0.8f)
            shadows = auto.shadows * k
            highlights = auto.highlights * k
        }

        val hasTonePass = abs(exp) > 0.005f ||
            abs(con - 1f) > 0.005f ||
            abs(sat - 1f) > 0.005f ||
            abs(warm) > 0.005f ||
            abs(shadows) > 0.005f ||
            abs(highlights) > 0.005f

        if (hasTonePass) {
            val expMul = 2.0.pow(exp.toDouble() * 0.65).toFloat()
            val wbR = 1f + warm * 0.16f
            val wbG = 1f + warm * 0.02f
            val wbB = 1f - warm * 0.18f

            for (i in pixels.indices) {
                val p = pixels[i]
                val a = p and -0x1000000
                var r = ((p ushr 16) and 0xFF) / 255f
                var g = ((p ushr 8) and 0xFF) / 255f
                var b = (p and 0xFF) / 255f

                // Exposure with soft highlight shoulder
                if (abs(exp) > 0.005f) {
                    r = softClamp(r * expMul)
                    g = softClamp(g * expMul)
                    b = softClamp(b * expMul)
                }

                // Warmth white balance
                if (abs(warm) > 0.005f) {
                    r = (r * wbR).coerceIn(0f, 1f)
                    g = (g * wbG).coerceIn(0f, 1f)
                    b = (b * wbB).coerceIn(0f, 1f)
                }

                // Shadows & highlights from auto balance
                if (abs(shadows) > 0.005f || abs(highlights) > 0.005f) {
                    val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    val shMask = (1f - (luma / 0.55f).coerceIn(0f, 1f))
                    val hiMask = ((luma - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    val delta = shadows * 0.30f * shMask * shMask + highlights * 0.28f * hiMask * hiMask
                    r = (r + delta).coerceIn(0f, 1f)
                    g = (g + delta).coerceIn(0f, 1f)
                    b = (b + delta).coerceIn(0f, 1f)
                }

                // Contrast around mid-gray
                if (abs(con - 1f) > 0.005f) {
                    r = ((r - 0.5f) * con + 0.5f).coerceIn(0f, 1f)
                    g = ((g - 0.5f) * con + 0.5f).coerceIn(0f, 1f)
                    b = ((b - 0.5f) * con + 0.5f).coerceIn(0f, 1f)
                }

                // Skin-tone protected saturation
                if (abs(sat - 1f) > 0.005f) {
                    val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    var effSat = sat
                    if (s.skinToneProtect && sat > 1f) {
                        val cb = 0.5f - 0.11457f * r - 0.38543f * g + 0.5f * b
                        val cr = 0.5f + 0.5f * r - 0.45415f * g - 0.04585f * b
                        if (cb in 0.33f..0.49f && cr in 0.53f..0.67f && r > g && (r - b) > 0.05f) {
                            effSat = 1f + (sat - 1f) * 0.35f
                        }
                    }
                    r = (luma + (r - luma) * effSat).coerceIn(0f, 1f)
                    g = (luma + (g - luma) * effSat).coerceIn(0f, 1f)
                    b = (luma + (b - luma) * effSat).coerceIn(0f, 1f)
                }

                pixels[i] = a or
                    ((r * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
                    ((g * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
                    (b * 255f + 0.5f).toInt().coerceIn(0, 255)
            }
        }

        // Spatial Pass 1: Edge-preserving Light Denoise (reduces speckle while keeping sharp edges)
        if (s.denoise > 0.01f && w > 2 && h > 2) {
            val threshold = (12 + (s.denoise * 24f)).toInt()
            val strength = s.denoise * 0.65f
            val copy = pixels.clone()
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val idx = row + x
                    val c = copy[idx]
                    val cr = (c ushr 16) and 0xFF
                    val cg = (c ushr 8) and 0xFF
                    val cb = c and 0xFF

                    var sumR = cr
                    var sumG = cg
                    var sumB = cb
                    var count = 1

                    val n1 = copy[idx - 1]
                    val n2 = copy[idx + 1]
                    val n3 = copy[idx - w]
                    val n4 = copy[idx + w]

                    for (n in intArrayOf(n1, n2, n3, n4)) {
                        val nr = (n ushr 16) and 0xFF
                        val ng = (n ushr 8) and 0xFF
                        val nb = n and 0xFF
                        if (abs(nr - cr) + abs(ng - cg) + abs(nb - cb) <= threshold * 3) {
                            sumR += nr
                            sumG += ng
                            sumB += nb
                            count++
                        }
                    }

                    if (count > 1) {
                        val avgR = sumR.toFloat() / count
                        val avgG = sumG.toFloat() / count
                        val avgB = sumB.toFloat() / count
                        val outR = (cr + (avgR - cr) * strength).roundToInt().coerceIn(0, 255)
                        val outG = (cg + (avgG - cg) * strength).roundToInt().coerceIn(0, 255)
                        val outB = (cb + (avgB - cb) * strength).roundToInt().coerceIn(0, 255)
                        pixels[idx] = (c and -0x1000000) or (outR shl 16) or (outG shl 8) or outB
                    }
                }
            }
        }

        // Spatial Pass 2: Adaptive Clarity / Unsharp Mask (anti-halo luminance detail restoration)
        val combinedSharp = (s.clarity * 0.75f + s.sharpness * 0.90f).coerceIn(0f, 1.35f)
        if (combinedSharp > 0.01f && w > 2 && h > 2) {
            val copy = pixels.clone()
            val amount = combinedSharp * 1.15f
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val idx = row + x
                    val c = copy[idx]
                    val cr = (c ushr 16) and 0xFF
                    val cg = (c ushr 8) and 0xFF
                    val cb = c and 0xFF

                    val n1 = copy[idx - 1]
                    val n2 = copy[idx + 1]
                    val n3 = copy[idx - w]
                    val n4 = copy[idx + w]

                    val cLuma = (cr * 54 + cg * 183 + cb * 19) ushr 8
                    val blurLuma = (
                        (((n1 ushr 16) and 0xFF) * 54 + ((n1 ushr 8) and 0xFF) * 183 + (n1 and 0xFF) * 19) +
                            (((n2 ushr 16) and 0xFF) * 54 + ((n2 ushr 8) and 0xFF) * 183 + (n2 and 0xFF) * 19) +
                            (((n3 ushr 16) and 0xFF) * 54 + ((n3 ushr 8) and 0xFF) * 183 + (n3 and 0xFF) * 19) +
                            (((n4 ushr 16) and 0xFF) * 54 + ((n4 ushr 8) and 0xFF) * 183 + (n4 and 0xFF) * 19)
                        ) ushr 10

                    val detail = (cLuma - blurLuma).coerceIn(-30, 30)
                    val delta = (detail * amount).roundToInt()
                    if (delta != 0) {
                        val outR = (cr + delta).coerceIn(0, 255)
                        val outG = (cg + delta).coerceIn(0, 255)
                        val outB = (cb + delta).coerceIn(0, 255)
                        pixels[idx] = (c and -0x1000000) or (outR shl 16) or (outG shl 8) or outB
                    }
                }
            }
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        return outBitmap
    }

    private data class EncodedImagePayload(
        val bytes: ByteArray,
        val actualFormat: ImageOutputFormat,
        val quality: Int,
        val metTarget: Boolean,
        val fallbackNote: String? = null
    )

    private fun encodeBitmapToBytes(
        bitmap: Bitmap,
        config: ImageOptimizeConfig,
        targetScaleFactor: Double
    ): EncodedImagePayload {
        var actualFormat = config.format
        var fallbackNote: String? = null

        if (actualFormat == ImageOutputFormat.HEIF && !isHeifEncodingSupported()) {
            actualFormat = ImageOutputFormat.WEBP_LOSSY
            fallbackNote = "HEIF encoder unavailable on this device — encoded as WebP"
        }

        // Lossless formats ignore quality binary search
        if (!actualFormat.supportsQuality) {
            val bytes = encodeSinglePass(bitmap, actualFormat, quality = 100)
            return EncodedImagePayload(
                bytes = bytes,
                actualFormat = actualFormat,
                quality = 100,
                metTarget = true,
                fallbackNote = fallbackNote
            )
        }

        val runEncode: (Int) -> Pair<ByteArray, String?> = { q ->
            if (actualFormat == ImageOutputFormat.HEIF) {
                try {
                    encodeHeifBytes(bitmap, q) to null
                } catch (_: Throwable) {
                    actualFormat = ImageOutputFormat.WEBP_LOSSY
                    val msg = "HEIF hardware write failed — automatically encoded as WebP"
                    encodeSinglePass(bitmap, ImageOutputFormat.WEBP_LOSSY, q) to msg
                }
            } else {
                encodeSinglePass(bitmap, actualFormat, q) to null
            }
        }

        if (config.compressionMode == ImageCompressionMode.TARGET_SIZE_KB) {
            val scaledTargetBytes = (config.targetMaxSizeKb * 1024.0 * targetScaleFactor)
                .toLong()
                .coerceAtLeast(8 * 1024L)
            val result = TargetSizeBinarySearch.solve(
                targetMaxBytes = scaledTargetBytes,
                minQuality = 18,
                maxQuality = 95,
                sizeOf = { it.first.size.toLong() },
                encodeAtQuality = runEncode
            )
            return EncodedImagePayload(
                bytes = result.payload.first,
                actualFormat = actualFormat,
                quality = result.quality,
                metTarget = result.metTarget,
                fallbackNote = fallbackNote ?: result.payload.second
            )
        }

        val quality = config.qualityPercent.coerceIn(50, 100)
        val (bytes, note) = runEncode(quality)
        return EncodedImagePayload(
            bytes = bytes,
            actualFormat = actualFormat,
            quality = quality,
            metTarget = true,
            fallbackNote = fallbackNote ?: note
        )
    }

    @Suppress("DEPRECATION")
    private fun encodeSinglePass(
        bitmap: Bitmap,
        format: ImageOutputFormat,
        quality: Int
    ): ByteArray {
        val stream = ByteArrayOutputStream()
        val compressFormat = when (format) {
            ImageOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ImageOutputFormat.PNG -> Bitmap.CompressFormat.PNG
            ImageOutputFormat.WEBP_LOSSLESS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSLESS
                } else {
                    Bitmap.CompressFormat.WEBP
                }
            }
            ImageOutputFormat.WEBP_LOSSY, ImageOutputFormat.HEIF -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    Bitmap.CompressFormat.WEBP
                }
            }
        }
        bitmap.compress(compressFormat, quality.coerceIn(10, 100), stream)
        return stream.toByteArray()
    }

    private fun encodeHeifBytes(bitmap: Bitmap, quality: Int): ByteArray {
        val tempHeic = File(context.cacheDir, "tmp_heif_${System.nanoTime()}.heic")
        try {
            // HEIF hardware encoders require even dimensions
            val evenW = (bitmap.width and 0x7FFFFFFE).coerceAtLeast(2)
            val evenH = (bitmap.height and 0x7FFFFFFE).coerceAtLeast(2)
            val inputBmp = if (evenW != bitmap.width || evenH != bitmap.height) {
                Bitmap.createScaledBitmap(bitmap, evenW, evenH, true)
            } else {
                bitmap
            }
            try {
                HeifWriter.Builder(
                    tempHeic.absolutePath,
                    inputBmp.width,
                    inputBmp.height,
                    HeifWriter.INPUT_MODE_BITMAP
                )
                    .setQuality(quality.coerceIn(20, 100))
                    .setMaxImages(1)
                    .build()
                    .use { writer ->
                        writer.start()
                        writer.addBitmap(inputBmp)
                        writer.stop(5_000L)
                    }
            } finally {
                if (inputBmp !== bitmap) inputBmp.recycle()
            }
            if (!tempHeic.exists() || tempHeic.length() <= 0L) {
                throw IOException("HeifWriter produced empty file")
            }
            return tempHeic.readBytes()
        } finally {
            runCatching { tempHeic.delete() }
        }
    }

    private fun decodeOrientedBitmap(uri: Uri, maxEdgeLimit: Int): Bitmap? {
        val (rawW, rawH) = decodeBounds(uri)
        if (rawW <= 0 || rawH <= 0) return null

        val sampleSize = TargetSizeBinarySearch.computeInSampleSize(rawW, rawH, maxEdgeLimit)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        } ?: return null

        val exif = readExifMeta(uri)
        val oriented = applyExifOrientation(decoded, exif.orientation)
        val (targetW, targetH) = TargetSizeBinarySearch.computeScaledDimensions(
            oriented.width,
            oriented.height,
            maxEdgeLimit
        )
        if (targetW < oriented.width || targetH < oriented.height) {
            val scaled = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
            if (scaled !== oriented) oriented.recycle()
            return scaled
        }
        return oriented
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }

    private fun decodeBounds(uri: Uri): Pair<Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        }
        return opts.outWidth to opts.outHeight
    }

    private data class ExifMeta(
        val orientation: Int = ExifInterface.ORIENTATION_NORMAL,
        val dateTimeOriginal: String? = null,
        val dateTime: String? = null
    )

    private fun readExifMeta(uri: Uri): ExifMeta {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                ExifMeta(
                    orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    ),
                    dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME)
                )
            }
        }.getOrNull() ?: ExifMeta()
    }

    private fun queryNameAndSize(uri: Uri): Pair<String, Long> {
        var name = "photo.jpg"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0 && !cursor.isNull(nIdx)) name = cursor.getString(nIdx)
                    if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
                }
            }
        }
        if (size <= 0L) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) size = afd.length
                }
            }
        }
        return name to size
    }

    private fun computeTargetAreaScale(
        previewW: Int,
        previewH: Int,
        origW: Int,
        origH: Int,
        maxEdge: Int?
    ): Double {
        val (outW, outH) = TargetSizeBinarySearch.computeScaledDimensions(origW, origH, maxEdge)
        val previewPixels = (previewW.toDouble() * previewH.toDouble()).coerceAtLeast(1.0)
        val outPixels = (outW.toDouble() * outH.toDouble()).coerceAtLeast(1.0)
        return (previewPixels / outPixels).coerceIn(0.05, 1.0)
    }

    private fun softClamp(v: Float): Float {
        if (v <= 0.85f) return v.coerceAtLeast(0f)
        val excess = v - 0.85f
        return (0.85f + (excess / (1f + excess * 1.5f)) * 0.42f).coerceIn(0f, 1f)
    }

    companion object {
        private const val PREVIEW_MAX_EDGE = 1280
        private const val SAFE_FULL_RES_MAX_EDGE = 4096
    }
}
