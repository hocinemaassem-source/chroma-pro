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
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.VideoMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hardware-accelerated GPU video export & smart compression pipeline built on Media3 Transformer.
 *
 * Applies:
 * 1. Exact CHROMA PRO OpenGL ES 3.0 grading shader ([ChromaColorGlEffect.forExport])
 * 2. Smart downscaling via Media3 [Presentation.createForShortSide] (never upscales)
 * 3. Safe OpenGL HDR-to-SDR tone mapping for HDR inputs
 * 4. Hardware H.264 / H.265 encoding with target bitrate & AAC audio
 * 5. Atomic save into MediaStore without overwriting the source video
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
        exportConfig: ExportConfig,
        onProgress: (Int) -> Unit,
        onSaving: () -> Unit,
        onCompleted: (SavedVideoResult) -> Unit,
        onError: (String) -> Unit
    ) {
        cancel()

        val exportCacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val tempFile = File(exportCacheDir, "render_${System.currentTimeMillis()}.mp4")
        activeTempFile = tempFile

        val videoEffects = mutableListOf<Effect>()
        val targetDims = exportConfig.resolveTargetDimensions(
            sourceWidth = metadata.displayWidth,
            sourceHeight = metadata.displayHeight
        )
        if (targetDims != null) {
            videoEffects += Presentation.createForWidthAndHeight(
                targetDims.first,
                targetDims.second,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        }
        videoEffects += ChromaColorGlEffect.forExport(
            params = gradingParams,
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
                            tempFile.delete()
                            onCompleted(saved)
                        } catch (t: Throwable) {
                            tempFile.delete()
                            onError(t.message ?: "Failed to save video to gallery")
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
                    tempFile.delete()
                    onError(exportException.localizedMessage ?: "Hardware export failed (${exportException.errorCodeName})")
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(composition, tempFile.absolutePath)
        startProgressPolling(transformer, onProgress)
    }

    fun cancel() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        activeTempFile?.delete()
        activeTempFile = null
    }

    private fun startProgressPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                mainHandler.postDelayed(this, 150L)
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }
}
