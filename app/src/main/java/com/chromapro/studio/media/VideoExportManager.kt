package com.chromapro.studio.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.chromapro.studio.gl.ChromaColorGlEffect
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.VideoMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Crash-proof hardware-accelerated GPU video export & smart compression pipeline
 * built on Media3 Transformer.
 *
 * Guarantees:
 * - Always renders to a safe app-private temporary MP4 in context.cacheDir/exports/
 * - Safely copies finished MP4 to MediaStore (Movies/ChromaPro) via ContentResolver.openOutputStream
 *   and deletes the temp cache file
 * - Every Media3/EGL/Codec call is wrapped in try/catch + Transformer.Listener.onError
 *   returning rich copyable diagnostic info instead of crashing
 */
@OptIn(UnstableApi::class)
class VideoExportManager(
    private val context: Context,
    private val mediaStoreSaver: MediaStoreSaver = MediaStoreSaver(context)
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null
    private var activeTempFile: File? = null

    fun startExport(
        scope: CoroutineScope,
        sourceUri: Uri,
        metadata: VideoMetadata,
        gradingParams: ColorGradingParams,
        lutPreset: CinematicLutPreset,
        lutIntensity: Float,
        aspectRatio: AspectRatioOption,
        exportConfig: ExportConfig,
        onProgress: (Int) -> Unit,
        onSaving: () -> Unit,
        onCompleted: (SavedVideoResult) -> Unit,
        onError: (userMessage: String, technicalDetails: String) -> Unit
    ) {
        cancel()

        val tempFile = try {
            val exportCacheDir = File(context.cacheDir, "exports").apply {
                if (!exists() && !mkdirs()) {
                    throw IllegalStateException("Cannot create cache export directory: $absolutePath")
                }
            }
            File(exportCacheDir, "render_${System.currentTimeMillis()}.mp4")
        } catch (t: Throwable) {
            onError(
                t.localizedMessage ?: "Failed to create temporary export file",
                formatTechnicalDetails("CacheSetup", t, metadata, exportConfig, aspectRatio)
            )
            return
        }
        activeTempFile = tempFile

        try {
            val videoEffects = mutableListOf<Effect>()
            val targetDims = exportConfig.resolveTargetDimensions(
                sourceWidth = metadata.displayWidth,
                sourceHeight = metadata.displayHeight,
                aspectRatio = aspectRatio
            )
            if (targetDims != null) {
                videoEffects += Presentation.createForWidthAndHeight(
                    targetDims.first,
                    targetDims.second,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            }
            videoEffects += ChromaColorGlEffect.forExport(
                params = gradingParams,
                lutPreset = lutPreset,
                lutIntensity = lutIntensity,
                hdrToneSafe = metadata.isHdr
            )

            val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                .setEffects(Effects(/* audioProcessors= */ emptyList(), videoEffects))
                .build()

            val sequence = EditedMediaItemSequence.Builder(editedMediaItem).build()
            val compositionBuilder = Composition.Builder(sequence)
            if (metadata.isHdr) {
                compositionBuilder.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            }
            val composition = compositionBuilder.build()

            val videoEncoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(exportConfig.videoBitrateBps)
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(videoEncoderSettings)
                .setEnableFallback(true)
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(exportConfig.codec.mimeType)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        onProgress(100)
                        onSaving()
                        scope.launch {
                            try {
                                val saved = mediaStoreSaver.saveExportedVideo(
                                    tempMp4File = tempFile,
                                    presetSlug = exportConfig.presetId.name
                                )
                                runCatching { tempFile.delete() }
                                activeTempFile = null
                                onCompleted(saved)
                            } catch (t: Throwable) {
                                runCatching { tempFile.delete() }
                                activeTempFile = null
                                onError(
                                    t.localizedMessage ?: "Failed to save video to Movies/ChromaPro",
                                    formatTechnicalDetails("MediaStoreSave", t, metadata, exportConfig, aspectRatio)
                                )
                            }
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        runCatching { tempFile.delete() }
                        activeTempFile = null
                        val summary = exportException.localizedMessage
                            ?: "Hardware export failed (${exportException.errorCodeName})"
                        onError(
                            summary,
                            formatTechnicalDetails(
                                stage = "Transformer:${exportException.errorCodeName}",
                                throwable = exportException,
                                metadata = metadata,
                                config = exportConfig,
                                aspectRatio = aspectRatio
                            )
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            transformer.start(composition, tempFile.absolutePath)
            startProgressPolling(transformer, onProgress)
        } catch (t: Throwable) {
            stopProgressPolling()
            activeTransformer = null
            runCatching { tempFile.delete() }
            activeTempFile = null
            onError(
                t.localizedMessage ?: "Export pipeline initialization error",
                formatTechnicalDetails("TransformerStart", t, metadata, exportConfig, aspectRatio)
            )
        }
    }

    fun cancel() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        runCatching { activeTempFile?.delete() }
        activeTempFile = null
    }

    private fun startProgressPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                try {
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(0, 99))
                    }
                } catch (_: Throwable) {
                    // Ignore transient polling errors if transformer just terminated
                }
                mainHandler.postDelayed(this, 160L)
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun formatTechnicalDetails(
        stage: String,
        throwable: Throwable,
        metadata: VideoMetadata,
        config: ExportConfig,
        aspectRatio: AspectRatioOption
    ): String {
        val causeChain = buildString {
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 5) {
                if (depth > 0) append("\nCaused by: ")
                append("${current.javaClass.simpleName}: ${current.message ?: "(no message)"}")
                current = current.cause
                depth++
            }
        }
        return """
Stage: $stage
Source: ${metadata.displayWidth}x${metadata.displayHeight} (${metadata.rotationDegrees}deg, ${metadata.colorTransferName})
Target: ${config.presetId.name} | ${config.resolution.label} | ${aspectRatio.shortLabel} | ${config.codec.label} @ ${config.videoBitrateMbps} Mbps
Error:
$causeChain
        """.trimIndent()
    }
}
