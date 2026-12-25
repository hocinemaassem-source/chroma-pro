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
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoMetadata
import com.chromapro.studio.model.VideoTrimRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Crash-proof hardware-accelerated GPU video & audio export pipeline built on Media3 Transformer.
 *
 * Guarantees:
 * - ALWAYS constructs Transformer.Builder and calls transformer.start() on Dispatchers.Main (Main Looper)
 * - Always renders to a writable temp file directly in context.cacheDir
 * - Copies finished output to MediaStore (Movies/HConverter or Music/HConverter) ONLY inside onCompleted()
 * - Supports Trim (ClippingConfiguration), Mute Audio (setRemoveAudio), Extract Audio Only (M4A/AAC),
 *   Aspect Ratio Framing (Original / 9:16 / 16:9 / 1:1 / 4:5), and GPU LUT/Color Shaders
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
        trimRange: VideoTrimRange = VideoTrimRange(),
        audioMode: VideoAudioMode = VideoAudioMode.KEEP_AUDIO,
        exportConfig: ExportConfig,
        onProgress: (Int) -> Unit,
        onSaving: () -> Unit,
        onCompleted: (SavedMediaResult) -> Unit,
        onError: (userMessage: String, technicalDetails: String) -> Unit
    ) {
        scope.launch(Dispatchers.Main) {
            startExportOnMainThread(
                scope = scope,
                sourceUri = sourceUri,
                metadata = metadata,
                gradingParams = gradingParams,
                lutPreset = lutPreset,
                lutIntensity = lutIntensity,
                aspectRatio = aspectRatio,
                trimRange = trimRange,
                audioMode = audioMode,
                exportConfig = exportConfig,
                onProgress = onProgress,
                onSaving = onSaving,
                onCompleted = onCompleted,
                onError = onError
            )
        }
    }

    private fun startExportOnMainThread(
        scope: CoroutineScope,
        sourceUri: Uri,
        metadata: VideoMetadata,
        gradingParams: ColorGradingParams,
        lutPreset: CinematicLutPreset,
        lutIntensity: Float,
        aspectRatio: AspectRatioOption,
        trimRange: VideoTrimRange,
        audioMode: VideoAudioMode,
        exportConfig: ExportConfig,
        onProgress: (Int) -> Unit,
        onSaving: () -> Unit,
        onCompleted: (SavedMediaResult) -> Unit,
        onError: (userMessage: String, technicalDetails: String) -> Unit
    ) {
        cancelOnMainThread()

        val isAudioOnly = audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY
        val ext = if (isAudioOnly) "m4a" else "mp4"

        val tempFile = try {
            val cacheDir = context.cacheDir
            if (!cacheDir.exists()) cacheDir.mkdirs()
            File(cacheDir, "export_${System.currentTimeMillis()}.$ext")
        } catch (t: Throwable) {
            onError(
                t.localizedMessage ?: "Failed to create temporary export file in cacheDir",
                formatTechnicalDetails("CacheSetup", t, metadata, exportConfig, aspectRatio, audioMode)
            )
            return
        }
        activeTempFile = tempFile

        try {
            val mediaItemBuilder = MediaItem.Builder().setUri(sourceUri)
            if (trimRange.hasActiveTrim(metadata.durationMs)) {
                val safeStart = trimRange.startMs.coerceIn(0L, metadata.durationMs)
                val safeEnd = if (trimRange.endMs <= 0L) {
                    metadata.durationMs
                } else {
                    trimRange.endMs.coerceIn(safeStart + 200L, metadata.durationMs)
                }
                mediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(safeStart)
                        .setEndPositionMs(safeEnd)
                        .build()
                )
            }
            val mediaItem = mediaItemBuilder.build()

            val editedItemBuilder = EditedMediaItem.Builder(mediaItem)
            if (isAudioOnly) {
                editedItemBuilder.setRemoveVideo(true)
            } else {
                if (audioMode == VideoAudioMode.MUTE_AUDIO) {
                    editedItemBuilder.setRemoveAudio(true)
                }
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
                editedItemBuilder.setEffects(Effects(/* audioProcessors= */ emptyList(), videoEffects))
            }
            val editedMediaItem = editedItemBuilder.build()

            val transformerBuilder = Transformer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .setAudioMimeType(MimeTypes.AUDIO_AAC)

            if (!isAudioOnly) {
                val videoEncoderSettings = VideoEncoderSettings.Builder()
                    .setBitrate(exportConfig.videoBitrateBps)
                    .build()
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(videoEncoderSettings)
                    .setEnableFallback(true)
                    .build()
                transformerBuilder
                    .setVideoMimeType(exportConfig.codec.mimeType)
                    .setEncoderFactory(encoderFactory)
            }

            val transformer = transformerBuilder
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        onProgress(100)
                        onSaving()
                        scope.launch(Dispatchers.Main) {
                            try {
                                val saved = if (isAudioOnly) {
                                    mediaStoreSaver.saveExportedAudio(
                                        tempM4aFile = tempFile,
                                        sourceName = metadata.displayName
                                    )
                                } else {
                                    mediaStoreSaver.saveExportedVideo(
                                        tempMp4File = tempFile,
                                        presetSlug = exportConfig.presetId.name
                                    )
                                }
                                runCatching { tempFile.delete() }
                                activeTempFile = null
                                onCompleted(saved)
                            } catch (t: Throwable) {
                                runCatching { tempFile.delete() }
                                activeTempFile = null
                                onError(
                                    t.localizedMessage ?: "Failed to save output to HConverter gallery",
                                    formatTechnicalDetails("MediaStoreSave", t, metadata, exportConfig, aspectRatio, audioMode)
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
                                aspectRatio = aspectRatio,
                                audioMode = audioMode
                            )
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            if (!isAudioOnly && metadata.isHdr) {
                val sequence = EditedMediaItemSequence.Builder(editedMediaItem).build()
                val composition = Composition.Builder(sequence)
                    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                    .build()
                transformer.start(composition, tempFile.absolutePath)
            } else {
                transformer.start(editedMediaItem, tempFile.absolutePath)
            }
            startProgressPolling(transformer, onProgress)
        } catch (t: Throwable) {
            stopProgressPolling()
            activeTransformer = null
            runCatching { tempFile.delete() }
            activeTempFile = null
            onError(
                t.localizedMessage ?: "Export pipeline initialization error",
                formatTechnicalDetails("TransformerStart", t, metadata, exportConfig, aspectRatio, audioMode)
            )
        }
    }

    fun cancel() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            cancelOnMainThread()
        } else {
            mainHandler.post { cancelOnMainThread() }
        }
    }

    private fun cancelOnMainThread() {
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
        aspectRatio: AspectRatioOption,
        audioMode: VideoAudioMode
    ): String {
        val causeChain = buildString {
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 6) {
                if (depth > 0) append("\nCaused by: ")
                append("${current.javaClass.name}: ${current.message ?: "(no message)"}")
                current = current.cause
                depth++
            }
        }
        return """
Stage: $stage
Source: ${metadata.displayWidth}x${metadata.displayHeight} (${metadata.rotationDegrees}deg, ${metadata.colorTransferName})
Target: ${config.presetId.name} | ${config.resolution.label} | ${aspectRatio.shortLabel} | ${audioMode.name} | ${config.codec.label} @ ${config.videoBitrateMbps} Mbps
Thread: ${Thread.currentThread().name}
Error:
$causeChain
        """.trimIndent()
    }
}
