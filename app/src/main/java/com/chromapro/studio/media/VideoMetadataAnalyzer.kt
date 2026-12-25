package com.chromapro.studio.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.chromapro.studio.ai.OfflineHistogramAnalyzer
import com.chromapro.studio.model.ExtractedKeyframe
import com.chromapro.studio.model.VideoAnalysisResult
import com.chromapro.studio.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Local-only video metadata & keyframe extractor.
 *
 * Strictly enforces CHROMA PRO privacy rules:
 * - Extracts only 1 to 3 representative frames via MediaMetadataRetriever
 * - Scales frames to max 720p (1280x720)
 * - Compresses each JPEG strictly under 100 KB
 * - Computes local RGB/luma histogram statistics for both AI metadata and Offline Fallback
 */
class VideoMetadataAnalyzer(private val context: Context) {

    suspend fun analyze(videoUri: Uri): VideoAnalysisResult = withContext(Dispatchers.IO) {
        val (displayName, fileSizeBytes) = queryDisplayNameAndSize(videoUri)

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)

            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1920
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1080
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L

            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull()
            val frameCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toLongOrNull()
            } else {
                null
            }
            val frameRate = when {
                captureFps != null && captureFps > 1f -> captureFps
                frameCount != null && durationMs > 0L ->
                    ((frameCount.toDouble() / (durationMs / 1000.0)).toFloat()).coerceIn(1f, 240f)
                else -> 30.0f
            }

            val (isHdr, colorTransferName) = detectColorTransfer(retriever)

            val timestampsUs = selectKeyframeTimestampsUs(durationMs)
            val keyframes = mutableListOf<ExtractedKeyframe>()
            val frameBuffers = mutableListOf<IntArray>()

            for (tsUs in timestampsUs) {
                val rawBitmap = extractScaledFrame(retriever, tsUs) ?: continue
                try {
                    val scaled = ensureMax720p(rawBitmap)
                    try {
                        val pixels = IntArray(scaled.width * scaled.height)
                        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
                        frameBuffers.add(pixels)

                        val jpegBytes = compressUnderLimit(scaled, MAX_KEYFRAME_BYTES)
                        keyframes.add(
                            ExtractedKeyframe(
                                timestampUs = tsUs,
                                width = scaled.width,
                                height = scaled.height,
                                jpegBytes = jpegBytes
                            )
                        )
                    } finally {
                        if (scaled !== rawBitmap) scaled.recycle()
                    }
                } finally {
                    rawBitmap.recycle()
                }
            }

            val histogramStats = OfflineHistogramAnalyzer.computeStatsFromArgb(
                framesArgb = frameBuffers,
                stride = 2
            )

            val metadata = VideoMetadata(
                displayName = displayName,
                width = width,
                height = height,
                rotationDegrees = rotation,
                durationMs = durationMs,
                frameRate = frameRate,
                bitrateBps = bitrateBps,
                fileSizeBytes = fileSizeBytes,
                isHdr = isHdr,
                colorTransferName = colorTransferName,
                averageLuma = histogramStats.meanLuma,
                shadowClippedFraction = histogramStats.shadowClipFraction,
                highlightClippedFraction = histogramStats.highlightClipFraction
            )

            VideoAnalysisResult(
                metadata = metadata,
                keyframes = keyframes,
                histogramStats = histogramStats
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledFrame(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                MAX_LONG_EDGE,
                MAX_LONG_EDGE
            ) ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    }

    private fun ensureMax720p(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longEdge = maxOf(w, h)
        val shortEdge = min(w, h)
        if (longEdge <= MAX_LONG_EDGE && shortEdge <= MAX_SHORT_EDGE) {
            return bitmap
        }
        val scale = min(
            MAX_LONG_EDGE.toFloat() / longEdge.toFloat(),
            MAX_SHORT_EDGE.toFloat() / shortEdge.toFloat()
        )
        val targetW = (w * scale).roundToInt().coerceAtLeast(2)
        val targetH = (h * scale).roundToInt().coerceAtLeast(2)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun compressUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val qualities = intArrayOf(80, 68, 56, 44, 34, 24)
        for (q in qualities) {
            stream.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, stream)
            if (stream.size() <= maxBytes) {
                return stream.toByteArray()
            }
        }
        // Final resize fallback if an unusually high-frequency frame still exceeds 100 KB
        val half = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width / 2).coerceAtLeast(160),
            (bitmap.height / 2).coerceAtLeast(90),
            true
        )
        return try {
            stream.reset()
            half.compress(Bitmap.CompressFormat.JPEG, 60, stream)
            stream.toByteArray()
        } finally {
            half.recycle()
        }
    }

    private fun detectColorTransfer(retriever: MediaMetadataRetriever): Pair<Boolean, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val transfer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)
                ?.toIntOrNull()
            return when (transfer) {
                MediaFormat.COLOR_TRANSFER_ST2084 -> true to "HDR10 / PQ (ST2084)"
                MediaFormat.COLOR_TRANSFER_HLG -> true to "HLG HDR"
                MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> false to "SDR (Rec.709)"
                MediaFormat.COLOR_TRANSFER_LINEAR -> false to "Linear"
                else -> false to "SDR"
            }
        }
        return false to "SDR"
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = "video.mp4"
        var size = 0L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    name = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    /**
     * Captures the video frame at [positionMs] into a full-resolution PNG inside cacheDir
     * for one-tap transfer to the H converter Image Studio.
     */
    suspend fun extractFrameToCachePng(
        videoUri: Uri,
        positionMs: Long
    ): java.io.File = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val timeUs = (positionMs.coerceAtLeast(0L)) * 1000L
            val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: throw java.io.IOException("Unable to extract video frame at ${positionMs}ms")
            try {
                val outFile = java.io.File(context.cacheDir, "captured_frame_${System.currentTimeMillis()}.png")
                outFile.outputStream().use { out ->
                    frame.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                outFile
            } finally {
                frame.recycle()
            }
        } finally {
            runCatching { retriever.release() }
        }
    }

    companion object {
        private const val MAX_LONG_EDGE = 1280
        private const val MAX_SHORT_EDGE = 720
        const val MAX_KEYFRAME_BYTES = 98 * 1024 // Strictly < 100 KB per keyframe

        internal fun selectKeyframeTimestampsUs(durationMs: Long): List<Long> {
            if (durationMs <= 0L) return listOf(0L)
            val durationUs = durationMs * 1000L
            return when {
                durationMs < 3_000L -> listOf((durationUs * 0.50).toLong())
                durationMs < 8_000L -> listOf((durationUs * 0.25).toLong(), (durationUs * 0.75).toLong())
                else -> listOf(
                    (durationUs * 0.18).toLong(),
                    (durationUs * 0.50).toLong(),
                    (durationUs * 0.82).toLong()
                )
            }
        }
    }
}
