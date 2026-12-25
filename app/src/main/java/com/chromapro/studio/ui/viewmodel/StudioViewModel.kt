package com.chromapro.studio.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.R
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.ai.HybridColoristEngine
import com.chromapro.studio.gl.ChromaColorGlEffect
import com.chromapro.studio.gl.GradingRenderState
import com.chromapro.studio.image.ImageOptimizerEngine
import com.chromapro.studio.media.ExportCoordinator
import com.chromapro.studio.media.QueueItemStatus
import com.chromapro.studio.media.QueuedExportJob
import com.chromapro.studio.media.SequentialQueueRunner
import com.chromapro.studio.media.VideoMetadataAnalyzer
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.HomeTab
import com.chromapro.studio.model.ImageOptimizeConfig
import com.chromapro.studio.model.ImageStudioUiState
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.model.VideoTrimRange
import com.chromapro.studio.security.ApiKeyStore
import com.chromapro.studio.security.CrashReporter
import com.chromapro.studio.security.CustomPresetStore
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.ExportHistoryStore
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.security.PresetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

@OptIn(UnstableApi::class)
class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val apiKeyStore = ApiKeyStore(application)
    private val customPresetStore = CustomPresetStore(application)
    private val exportHistoryStore = ExportHistoryStore(application)
    private val geminiClient = GeminiColoristClient()
    private val metadataAnalyzer = VideoMetadataAnalyzer(application)
    private val hybridColorist = HybridColoristEngine(application, geminiClient)
    private val imageOptimizerEngine = ImageOptimizerEngine(application)

    private val directQueueRunner = SequentialQueueRunner(
        context = application,
        scope = viewModelScope,
        onProgressNotify = { _, _ -> },
        onAllFinished = {}
    )

    private val renderStateRef = AtomicReference(GradingRenderState())
    private val liveGlEffect = ChromaColorGlEffect.forLivePreview(renderStateRef)

    val player: ExoPlayer = ExoPlayer.Builder(application).build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
        setVideoEffects(listOf(liveGlEffect))
    }

    private val initialKey = apiKeyStore.getApiKey()
    private val _uiState = MutableStateFlow(
        StudioUiState(
            hasApiKey = !initialKey.isNullOrBlank(),
            savedKeyMasked = ApiKeyStore.maskKey(initialKey),
            apiKeyEndpointLabel = initialKey?.let { GeminiColoristClient.detectEndpointLabel(it) }.orEmpty(),
            geminiModelId = apiKeyStore.getModelId(),
            appLanguage = apiKeyStore.getLanguage(),
            customPresets = customPresetStore.loadAll(),
            exportHistory = exportHistoryStore.loadAll(),
            imageStudio = ImageStudioUiState(
                heifSupported = imageOptimizerEngine.isHeifEncodingSupported()
            ),
            lastCrashLog = CrashReporter.getLastCrashLog(application)
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var gradeJob: Job? = null
    private var testKeyJob: Job? = null
    private var imageInspectJob: Job? = null
    private var imagePreviewJob: Job? = null
    private var photoAiJob: Job? = null
    private var lastPausedRedrawMs: Long = 0L
    private var savedPosBeforeExportMs: Long = 0L
    private var playerDetachedForExport: Boolean = false

    init {
        observeExportCoordinator()
    }

    private fun observeExportCoordinator() {
        viewModelScope.launch {
            ExportCoordinator.state.collect { exportState ->
                val wasDetached = playerDetachedForExport
                val isFinished = exportState is ExportUiState.Completed ||
                    exportState is ExportUiState.Failed ||
                    exportState is ExportUiState.Idle

                _uiState.update { state ->
                    state.copy(
                        exportState = exportState,
                        exportErrorDialogDetails = if (exportState is ExportUiState.Failed) {
                            exportState.technicalDetails
                        } else {
                            state.exportErrorDialogDetails
                        }
                    )
                }

                if (wasDetached && isFinished) {
                    reattachPreviewPlayerAfterExport()
                }
            }
        }

        viewModelScope.launch {
            ExportCoordinator.queueSnapshot.collect { snap ->
                val savedImages = snap.items
                    .filter { it.mediaType == ExportMediaType.IMAGE && it.status == QueueItemStatus.COMPLETED }
                    .mapNotNull { it.savedUri }

                _uiState.update { state ->
                    state.copy(
                        queueSnapshot = snap,
                        imageStudio = if (savedImages.isNotEmpty()) {
                            state.imageStudio.copy(lastSavedBatchUris = savedImages)
                        } else {
                            state.imageStudio
                        }
                    )
                }
            }
        }

        viewModelScope.launch {
            ExportCoordinator.historyVersion.collect {
                val updatedHistory = exportHistoryStore.loadAll()
                _uiState.update { it.copy(exportHistory = updatedHistory) }
            }
        }
    }

    fun selectHomeTab(tab: HomeTab) {
        if (tab != HomeTab.VIDEO && player.isPlaying) {
            player.pause()
        }
        _uiState.update { it.copy(homeTab = tab) }
    }

    fun openQueueSheet() {
        _uiState.update {
            it.copy(
                showQueueSheet = true,
                showExportSheet = false
            )
        }
    }

    fun dismissQueueSheet() {
        _uiState.update { it.copy(showQueueSheet = false) }
    }

    fun removePendingQueueItem(id: String) {
        ExportCoordinator.removePendingItem(id)
    }

    fun consumeQueueSnackbar() {
        _uiState.update { it.copy(queueSnackbarMessage = null) }
    }

    fun exitVideoEditor() {
        analyzeJob?.cancel()
        gradeJob?.cancel()
        runCatching {
            player.pause()
            if (!isExportActive()) {
                player.stop()
                player.clearMediaItems()
            }
        }
        _uiState.update {
            it.copy(
                selectedVideoUri = null,
                analysisResult = null,
                isAnalyzingVideo = false,
                isGrading = false,
                showExportSheet = false,
                isExportPreviewMode = false,
                compareSplitEnabled = false,
                holdOriginal = false,
                errorBanner = null
            )
        }
    }

    fun exitPhotoEditor() {
        imageInspectJob?.cancel()
        imagePreviewJob?.cancel()
        photoAiJob?.cancel()
        val oldPreview = _uiState.value.imageStudio.preview
        _uiState.update {
            it.copy(
                imageStudio = it.imageStudio.copy(
                    selectedImages = emptyList(),
                    activeIndex = 0,
                    preview = null,
                    isInspectingImages = false,
                    isBuildingPreview = false,
                    isAiTuningPhoto = false,
                    photoAiSource = GradingSource.NONE,
                    photoAiFallbackReason = null,
                    statusBanner = null
                )
            )
        }
        if (oldPreview != null) {
            viewModelScope.launch {
                delay(120L)
                runCatching {
                    if (!oldPreview.originalBitmap.isRecycled) oldPreview.originalBitmap.recycle()
                    if (!oldPreview.compressedBitmap.isRecycled) oldPreview.compressedBitmap.recycle()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // VIDEO STUDIO
    // -------------------------------------------------------------------------

    fun onVideoSelected(uri: Uri) {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        analyzeJob?.cancel()
        gradeJob?.cancel()
        if (!isExportActive()) {
            ExportCoordinator.resetVideoStateToIdle()
        }
        playerDetachedForExport = false

        _uiState.update {
            it.copy(
                homeTab = HomeTab.VIDEO,
                selectedVideoUri = uri,
                analysisResult = null,
                isAnalyzingVideo = true,
                isGrading = false,
                gradingParams = ColorGradingParams.Neutral,
                lutPreset = CinematicLutPreset.NONE,
                lutIntensity = 0.75f,
                aspectRatio = AspectRatioOption.ORIGINAL,
                trimRange = VideoTrimRange(),
                audioMode = VideoAudioMode.KEEP_AUDIO,
                gradingSource = GradingSource.NONE,
                fallbackReason = null,
                compareSplitEnabled = false,
                splitPosition = 0.5f,
                holdOriginal = false,
                isExportPreviewMode = false,
                exportState = ExportUiState.Idle,
                exportErrorDialogDetails = null,
                errorBanner = null
            )
        }
        syncRenderState()
        attachLiveEffectsToPlayer(uri, seekPositionMs = 0L, autoPlay = true)

        analyzeJob = viewModelScope.launch {
            try {
                val result = metadataAnalyzer.analyze(uri)
                _uiState.update { state ->
                    val updatedExport = ExportConfig.forPreset(
                        presetId = state.exportConfig.presetId,
                        sourceBitrateBps = result.metadata.bitrateBps.takeIf { it > 0L } ?: 18_000_000L
                    )
                    state.copy(
                        analysisResult = result,
                        isAnalyzingVideo = false,
                        trimRange = VideoTrimRange(0L, result.metadata.durationMs),
                        exportConfig = updatedExport
                    )
                }
                syncRenderState()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isAnalyzingVideo = false,
                        errorBanner = t.localizedMessage ?: "Failed to inspect video"
                    )
                }
            }
        }
    }

    fun runHybridAutoGrade(forceOffline: Boolean = false) {
        val analysis = _uiState.value.analysisResult ?: return
        gradeJob?.cancel()
        val isArabic = isArabicActive()

        _uiState.update {
            it.copy(
                isGrading = true,
                fallbackReason = null,
                errorBanner = null
            )
        }

        gradeJob = viewModelScope.launch {
            val result = hybridColorist.grade(
                analysis = analysis,
                apiKey = apiKeyStore.getApiKey(),
                isArabic = isArabic,
                modelId = _uiState.value.geminiModelId,
                forceOffline = forceOffline
            )
            _uiState.update {
                it.copy(
                    isGrading = false,
                    gradingParams = result.params,
                    gradingSource = result.source,
                    fallbackReason = result.fallbackReason,
                    holdOriginal = false
                )
            }
            syncRenderState(triggerPausedRedraw = true)
        }
    }

    fun updateGradingParams(transform: (ColorGradingParams) -> ColorGradingParams) {
        _uiState.update { state ->
            val updated = transform(state.gradingParams).sanitized()
            state.copy(
                gradingParams = updated,
                gradingSource = GradingSource.MANUAL,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun selectLutPreset(preset: CinematicLutPreset) {
        _uiState.update {
            it.copy(
                lutPreset = preset,
                holdOriginal = false,
                gradingSource = if (preset == CinematicLutPreset.NONE && it.gradingParams.isIdentity()) {
                    GradingSource.NONE
                } else {
                    GradingSource.MANUAL
                }
            )
        }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun updateLutIntensity(intensity: Float) {
        _uiState.update {
            it.copy(
                lutIntensity = intensity.coerceIn(0f, 1f),
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun selectAspectRatio(aspectRatio: AspectRatioOption) {
        if (_uiState.value.aspectRatio == aspectRatio) return
        _uiState.update { it.copy(aspectRatio = aspectRatio) }
        val uri = _uiState.value.selectedVideoUri ?: return
        if (!playerDetachedForExport) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.isPlaying
            attachLiveEffectsToPlayer(uri, seekPositionMs = pos, autoPlay = wasPlaying)
        }
    }

    fun updateTrimRange(startMs: Long, endMs: Long) {
        val total = _uiState.value.analysisResult?.metadata?.durationMs ?: return
        if (total <= 0L) return
        val safeStart = startMs.coerceIn(0L, (total - 300L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn((safeStart + 300L).coerceAtMost(total), total)
        _uiState.update { it.copy(trimRange = VideoTrimRange(safeStart, safeEnd)) }
    }

    fun applyTrimToPreview() {
        val uri = _uiState.value.selectedVideoUri ?: return
        if (!playerDetachedForExport) {
            attachLiveEffectsToPlayer(uri, seekPositionMs = 0L, autoPlay = player.isPlaying)
        }
    }

    fun selectAudioMode(mode: VideoAudioMode) {
        _uiState.update { it.copy(audioMode = mode) }
        if (!playerDetachedForExport) {
            player.volume = if (mode == VideoAudioMode.MUTE_AUDIO || _uiState.value.isMuted) 0f else 1f
        }
    }

    fun toggleLiveHistogramOverlay() {
        _uiState.update { it.copy(showLiveHistogramOverlay = !it.showLiveHistogramOverlay) }
    }

    /**
     * One-tap Extract Frame to Image Studio: captures the current video frame as a PNG,
     * transfers active grading sliders into the Image Studio, and switches to the Images tab.
     */
    fun extractCurrentFrameToImageStudio() {
        val uri = _uiState.value.selectedVideoUri ?: return
        val posMs = player.currentPosition.coerceAtLeast(0L)
        val trimOffset = _uiState.value.trimRange.startMs
        val absolutePosMs = posMs + trimOffset
        val currentGrade = _uiState.value.gradingParams

        _uiState.update { it.copy(isCapturingFrame = true, errorBanner = null) }

        viewModelScope.launch {
            try {
                val pngFile = metadataAnalyzer.extractFrameToCachePng(uri, absolutePosMs)
                val app = getApplication<Application>()
                val frameUri = FileProvider.getUriForFile(
                    app,
                    "${app.packageName}.fileprovider",
                    pngFile
                )
                player.pause()
                _uiState.update { state ->
                    state.copy(
                        isCapturingFrame = false,
                        homeTab = HomeTab.IMAGES,
                        imageStudio = state.imageStudio.copy(
                            config = state.imageStudio.config.copy(
                                enhance = state.imageStudio.config.enhance.copy(
                                    exposure = currentGrade.exposure.coerceIn(-1.5f, 1.5f),
                                    contrast = currentGrade.contrast.coerceIn(0.6f, 1.5f),
                                    saturation = currentGrade.saturation.coerceIn(0f, 1.8f),
                                    warmth = currentGrade.warmth.coerceIn(-1f, 1f),
                                    sharpness = currentGrade.sharpness.coerceIn(0f, 1f),
                                    skinToneProtect = currentGrade.skinToneProtect
                                )
                            )
                        )
                    )
                }
                onImagesSelected(listOf(frameUri))
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isCapturingFrame = false,
                        errorBanner = t.localizedMessage ?: "Failed to extract video frame"
                    )
                }
            }
        }
    }

    fun saveCustomPreset(name: String, kind: PresetKind = PresetKind.VIDEO) {
        val s = _uiState.value
        val preset = if (kind == PresetKind.VIDEO) {
            CustomUserPreset(
                name = name.trim().ifEmpty { "Video Look" },
                kind = PresetKind.VIDEO,
                params = s.gradingParams.sanitized(),
                lutPresetId = s.lutPreset.name,
                lutIntensity = s.lutIntensity,
                aspectRatioId = s.aspectRatio.name
            )
        } else {
            val e = s.imageStudio.config.enhance.sanitized()
            CustomUserPreset(
                name = name.trim().ifEmpty { "Photo Look" },
                kind = PresetKind.IMAGE,
                params = ColorGradingParams(
                    exposure = e.exposure,
                    contrast = e.contrast,
                    saturation = e.saturation,
                    warmth = e.warmth,
                    sharpness = e.sharpness,
                    skinToneProtect = e.skinToneProtect
                ),
                imageClarity = e.clarity,
                imageDenoise = e.denoise,
                imageAutoBalance = e.autoBalance,
                imageAutoBalanceIntensity = e.autoBalanceIntensity
            )
        }
        val updated = customPresetStore.savePreset(preset)
        _uiState.update { it.copy(customPresets = updated) }
    }

    fun applyCustomPreset(preset: CustomUserPreset) {
        if (preset.kind == PresetKind.IMAGE) {
            updateImageConfig { cfg ->
                cfg.copy(
                    enhance = cfg.enhance.copy(
                        exposure = preset.params.exposure.coerceIn(-1.5f, 1.5f),
                        contrast = preset.params.contrast.coerceIn(0.6f, 1.5f),
                        saturation = preset.params.saturation.coerceIn(0f, 1.8f),
                        warmth = preset.params.warmth.coerceIn(-1f, 1f),
                        sharpness = preset.params.sharpness.coerceIn(0f, 1f),
                        skinToneProtect = preset.params.skinToneProtect,
                        clarity = preset.imageClarity,
                        denoise = preset.imageDenoise,
                        autoBalance = preset.imageAutoBalance,
                        autoBalanceIntensity = preset.imageAutoBalanceIntensity
                    ).sanitized()
                )
            }
            return
        }

        val ratio = AspectRatioOption.fromNameOrOriginal(preset.aspectRatioId)
        val ratioChanged = ratio != _uiState.value.aspectRatio
        _uiState.update {
            it.copy(
                gradingParams = preset.params.sanitized(),
                lutPreset = CinematicLutPreset.fromNameOrNone(preset.lutPresetId),
                lutIntensity = preset.lutIntensity.coerceIn(0f, 1f),
                aspectRatio = ratio,
                gradingSource = GradingSource.MANUAL,
                fallbackReason = null,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
        val uri = _uiState.value.selectedVideoUri
        if (ratioChanged && uri != null && !playerDetachedForExport) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            attachLiveEffectsToPlayer(uri, seekPositionMs = pos, autoPlay = player.isPlaying)
        }
    }

    fun deleteCustomPreset(id: String) {
        val updated = customPresetStore.deletePreset(id)
        _uiState.update { it.copy(customPresets = updated) }
    }

    fun resetGrading() {
        val ratioChanged = _uiState.value.aspectRatio != AspectRatioOption.ORIGINAL
        val total = _uiState.value.analysisResult?.metadata?.durationMs ?: 0L
        _uiState.update {
            it.copy(
                gradingParams = ColorGradingParams.Neutral,
                lutPreset = CinematicLutPreset.NONE,
                lutIntensity = 0.75f,
                aspectRatio = AspectRatioOption.ORIGINAL,
                trimRange = VideoTrimRange(0L, total),
                audioMode = VideoAudioMode.KEEP_AUDIO,
                gradingSource = GradingSource.NONE,
                fallbackReason = null,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
        val uri = _uiState.value.selectedVideoUri
        if (ratioChanged && uri != null && !playerDetachedForExport) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            attachLiveEffectsToPlayer(uri, seekPositionMs = pos, autoPlay = player.isPlaying)
        }
    }

    fun toggleCompareSplit() {
        _uiState.update {
            it.copy(
                compareSplitEnabled = !it.compareSplitEnabled,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun updateSplitPosition(position: Float) {
        _uiState.update { it.copy(splitPosition = position.coerceIn(0.05f, 0.95f)) }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun setHoldOriginal(holding: Boolean) {
        _uiState.update { it.copy(holdOriginal = holding) }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun toggleMute() {
        val newMuted = !_uiState.value.isMuted
        player.volume = if (newMuted || _uiState.value.audioMode == VideoAudioMode.MUTE_AUDIO) 0f else 1f
        _uiState.update { it.copy(isMuted = newMuted) }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openExportSheet() {
        _uiState.update { it.copy(showExportSheet = true, isExportPreviewMode = false) }
    }

    fun enterExportPreviewMode() {
        _uiState.update {
            it.copy(
                showExportSheet = false,
                isExportPreviewMode = true,
                compareSplitEnabled = false,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
        if (!player.isPlaying && player.playbackState == Player.STATE_READY) {
            player.play()
        }
    }

    fun exitExportPreviewMode(reopenSheet: Boolean) {
        _uiState.update {
            it.copy(
                isExportPreviewMode = false,
                showExportSheet = reopenSheet
            )
        }
    }

    fun dismissExportSheet() {
        if (isExportActive()) return
        ExportCoordinator.resetVideoStateToIdle()
        _uiState.update { it.copy(showExportSheet = false, exportState = ExportUiState.Idle) }
    }

    fun dismissExportErrorDialog() {
        _uiState.update { it.copy(exportErrorDialogDetails = null) }
    }

    fun selectExportPreset(presetId: ExportPresetId) {
        val sourceBitrate = _uiState.value.analysisResult?.metadata?.bitrateBps
            ?.takeIf { it > 0L } ?: 18_000_000L
        _uiState.update {
            it.copy(exportConfig = ExportConfig.forPreset(presetId, sourceBitrate))
        }
    }

    fun updateCustomExport(
        resolution: TargetResolution? = null,
        bitrateMbps: Float? = null,
        codec: VideoCodec? = null
    ) {
        _uiState.update { state ->
            val current = state.exportConfig
            state.copy(
                exportConfig = current.copy(
                    presetId = ExportPresetId.CUSTOM,
                    resolution = resolution ?: current.resolution,
                    videoBitrateMbps = (bitrateMbps ?: current.videoBitrateMbps).coerceIn(1.5f, 40f),
                    codec = codec ?: current.codec
                )
            )
        }
    }

    /**
     * Cleanly releases ExoPlayer's EGL context & hardware decoder BEFORE queuing into
     * ExportForegroundService (with automatic direct Dispatchers.Main fallback).
     */
    fun startHardwareExport(addToQueueOnly: Boolean = false) {
        val state = _uiState.value
        val sourceUri = state.selectedVideoUri ?: return
        val metadata = state.analysisResult?.metadata ?: return

        savedPosBeforeExportMs = player.currentPosition.coerceAtLeast(0L)
        playerDetachedForExport = true
        runCatching {
            player.pause()
            player.stop()
            player.clearMediaItems()
            player.setVideoEffects(emptyList())
        }

        val queuedMsg = if (addToQueueOnly) {
            getApplication<Application>().getString(R.string.queue_added_snackbar)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                showExportSheet = !addToQueueOnly,
                queueSnackbarMessage = queuedMsg ?: it.queueSnackbarMessage,
                isExportPreviewMode = false,
                exportErrorDialogDetails = null,
                exportState = ExportUiState.Running(0)
            )
        }

        val job = QueuedExportJob.VideoJob(
            sourceUri = sourceUri,
            metadata = metadata,
            gradingParams = state.gradingParams.sanitized(),
            lutPreset = state.lutPreset,
            lutIntensity = state.lutIntensity,
            aspectRatio = state.aspectRatio,
            trimRange = state.trimRange,
            audioMode = state.audioMode,
            exportConfig = state.exportConfig
        )

        viewModelScope.launch(Dispatchers.Main) {
            delay(180L)
            ExportCoordinator.enqueueAndStart(
                context = getApplication(),
                jobs = listOf(job),
                onDirectMainFallback = { directQueueRunner.startIfIdle() }
            )
        }
    }

    fun cancelExport() {
        directQueueRunner.cancel()
        ExportCoordinator.cancelAll(getApplication())
    }

    // -------------------------------------------------------------------------
    // IMAGE COMPRESSOR & ENHANCER STUDIO
    // -------------------------------------------------------------------------

    fun onImagesSelected(uris: List<Uri>) {
        if (uris.isEmpty()) return
        imageInspectJob?.cancel()
        imagePreviewJob?.cancel()

        _uiState.update { state ->
            state.copy(
                imageStudio = state.imageStudio.copy(
                    isInspectingImages = true,
                    lastSavedBatchUris = emptyList(),
                    statusBanner = null,
                    photoAiFallbackReason = null
                )
            )
        }

        imageInspectJob = viewModelScope.launch {
            val inspected = uris.mapNotNull { uri ->
                runCatching { imageOptimizerEngine.inspectSelectedImage(uri) }.getOrNull()
            }
            if (inspected.isEmpty()) {
                _uiState.update {
                    it.copy(
                        imageStudio = it.imageStudio.copy(isInspectingImages = false),
                        errorBanner = "Unable to read selected image(s)"
                    )
                }
                return@launch
            }
            _uiState.update { state ->
                state.copy(
                    imageStudio = state.imageStudio.copy(
                        selectedImages = inspected,
                        activeIndex = 0,
                        isInspectingImages = false,
                        splitPosition = 0.5f
                    )
                )
            }
            scheduleImagePreviewRebuild(debounceMs = 0L)
        }
    }

    fun selectActiveImageIndex(index: Int) {
        val list = _uiState.value.imageStudio.selectedImages
        if (index !in list.indices || index == _uiState.value.imageStudio.activeIndex) return
        _uiState.update { it.copy(imageStudio = it.imageStudio.copy(activeIndex = index)) }
        scheduleImagePreviewRebuild(debounceMs = 0L)
    }

    fun updateImageConfig(transform: (ImageOptimizeConfig) -> ImageOptimizeConfig) {
        _uiState.update { state ->
            state.copy(
                imageStudio = state.imageStudio.copy(
                    config = transform(state.imageStudio.config),
                    statusBanner = null
                )
            )
        }
        scheduleImagePreviewRebuild(debounceMs = 180L)
    }

    fun updateImageSplitPosition(position: Float) {
        _uiState.update { state ->
            state.copy(imageStudio = state.imageStudio.copy(splitPosition = position.coerceIn(0.05f, 0.95f)))
        }
    }

    fun resetImageEnhancements() {
        updateImageConfig { it.copy(enhance = com.chromapro.studio.model.ImageEnhanceSettings()) }
        _uiState.update {
            it.copy(
                imageStudio = it.imageStudio.copy(
                    photoAiSource = GradingSource.NONE,
                    photoAiFallbackReason = null
                )
            )
        }
    }

    fun runAiPhotoAutoTune(forceOffline: Boolean = false) {
        val active = _uiState.value.imageStudio.activeImage ?: return
        photoAiJob?.cancel()
        val isArabic = isArabicActive()

        _uiState.update {
            it.copy(
                imageStudio = it.imageStudio.copy(
                    isAiTuningPhoto = true,
                    photoAiFallbackReason = null
                )
            )
        }

        photoAiJob = viewModelScope.launch {
            try {
                val thumb = imageOptimizerEngine.extractThumbnailForAi(active.uri)
                val result = hybridColorist.autoTunePhoto(
                    thumbnailJpeg = thumb.jpegBytes,
                    width = thumb.width,
                    height = thumb.height,
                    stats = thumb.stats,
                    apiKey = apiKeyStore.getApiKey(),
                    isArabic = isArabic,
                    modelId = _uiState.value.geminiModelId,
                    forceOffline = forceOffline
                )
                val p = result.params
                _uiState.update { state ->
                    state.copy(
                        imageStudio = state.imageStudio.copy(
                            isAiTuningPhoto = false,
                            photoAiSource = result.source,
                            photoAiFallbackReason = result.fallbackReason,
                            config = state.imageStudio.config.copy(
                                enhance = state.imageStudio.config.enhance.copy(
                                    exposure = p.exposure.coerceIn(-1.5f, 1.5f),
                                    contrast = p.contrast.coerceIn(0.6f, 1.5f),
                                    saturation = p.saturation.coerceIn(0f, 1.8f),
                                    warmth = p.warmth.coerceIn(-1f, 1f),
                                    sharpness = p.sharpness.coerceIn(0f, 1f),
                                    skinToneProtect = p.skinToneProtect,
                                    reasoning = p.reasoning
                                ).sanitized()
                            )
                        )
                    )
                }
                scheduleImagePreviewRebuild(debounceMs = 0L)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        imageStudio = it.imageStudio.copy(
                            isAiTuningPhoto = false,
                            photoAiFallbackReason = t.localizedMessage ?: "Auto-tune failed"
                        )
                    )
                }
            }
        }
    }

    fun startImageOptimizationQueue() {
        val imgState = _uiState.value.imageStudio
        if (imgState.selectedImages.isEmpty()) return

        val jobs = imgState.selectedImages.map { item ->
            QueuedExportJob.ImageJob(
                item = item,
                config = imgState.config
            )
        }

        _uiState.update {
            it.copy(
                homeTab = HomeTab.HISTORY,
                imageStudio = it.imageStudio.copy(lastSavedBatchUris = emptyList())
            )
        }

        ExportCoordinator.enqueueAndStart(
            context = getApplication(),
            jobs = jobs,
            onDirectMainFallback = { directQueueRunner.startIfIdle() }
        )
    }

    private fun scheduleImagePreviewRebuild(debounceMs: Long) {
        val active = _uiState.value.imageStudio.activeImage ?: return
        val configSnapshot = _uiState.value.imageStudio.config
        imagePreviewJob?.cancel()
        imagePreviewJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(imageStudio = it.imageStudio.copy(isBuildingPreview = true)) }
            try {
                val comparison = imageOptimizerEngine.buildPreviewComparison(active, configSnapshot)
                val previous = _uiState.value.imageStudio.preview
                _uiState.update {
                    it.copy(
                        imageStudio = it.imageStudio.copy(
                            preview = comparison,
                            isBuildingPreview = false
                        )
                    )
                }
                // Recycle displaced preview bitmaps safely after Compose swaps reference
                if (previous != null && previous !== comparison) {
                    delay(120L)
                    runCatching {
                        if (!previous.originalBitmap.isRecycled) previous.originalBitmap.recycle()
                        if (!previous.compressedBitmap.isRecycled) previous.compressedBitmap.recycle()
                    }
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        imageStudio = it.imageStudio.copy(
                            isBuildingPreview = false,
                            statusBanner = t.localizedMessage ?: "Preview failed"
                        )
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // HISTORY & SETTINGS
    // -------------------------------------------------------------------------

    fun deleteHistoryEntry(id: String) {
        val updated = exportHistoryStore.deleteEntry(id)
        _uiState.update { it.copy(exportHistory = updated) }
    }

    fun clearHistory() {
        val updated = exportHistoryStore.clearAll()
        _uiState.update { it.copy(exportHistory = updated) }
    }

    fun clearFinishedQueue() {
        ExportCoordinator.clearFinishedQueueItems()
    }

    fun clearLastCrashLog() {
        CrashReporter.clearLastCrashLog(getApplication())
        _uiState.update { it.copy(lastCrashLog = null) }
    }

    fun openSettings() {
        val currentKey = apiKeyStore.getApiKey()
        _uiState.update {
            it.copy(
                showSettingsDialog = true,
                hasApiKey = !currentKey.isNullOrBlank(),
                savedKeyMasked = ApiKeyStore.maskKey(currentKey),
                apiKeyEndpointLabel = currentKey?.let { k -> GeminiColoristClient.detectEndpointLabel(k) }.orEmpty(),
                geminiModelId = apiKeyStore.getModelId(),
                apiKeySaveMessage = null,
                apiKeySaveIsError = false,
                apiKeyTestResult = null
            )
        }
    }

    fun dismissSettings() {
        testKeyJob?.cancel()
        _uiState.update {
            it.copy(
                showSettingsDialog = false,
                isTestingApiKey = false,
                apiKeySaveMessage = null,
                apiKeySaveIsError = false
            )
        }
    }

    fun saveApiKey(newKey: String): Boolean {
        val result = apiKeyStore.saveApiKey(newKey)
        val app = getApplication<Application>()
        if (result.success && !result.sanitizedKey.isNullOrEmpty()) {
            val saved = result.sanitizedKey
            val okMsg = if (isArabicActive()) {
                "تم حفظ المفتاح بنجاح"
            } else {
                app.getString(R.string.settings_api_saved_ok)
            }
            _uiState.update {
                it.copy(
                    hasApiKey = true,
                    savedKeyMasked = ApiKeyStore.maskKey(saved),
                    apiKeyEndpointLabel = GeminiColoristClient.detectEndpointLabel(saved),
                    apiKeySaveMessage = okMsg,
                    apiKeySaveIsError = false,
                    apiKeyTestResult = null
                )
            }
            return true
        } else {
            val errMsg = result.errorMessage ?: "Failed to save API key"
            _uiState.update {
                it.copy(
                    apiKeySaveMessage = errMsg,
                    apiKeySaveIsError = true
                )
            }
            return false
        }
    }

    fun saveGeminiModelId(rawModelId: String) {
        val saved = apiKeyStore.saveModelId(rawModelId)
        val msg = getApplication<Application>().getString(R.string.settings_model_saved, saved)
        _uiState.update {
            it.copy(
                geminiModelId = saved,
                apiKeySaveMessage = msg,
                apiKeySaveIsError = false,
                apiKeyTestResult = null
            )
        }
    }

    fun clearApiKey() {
        apiKeyStore.clearApiKey()
        val msg = if (isArabicActive()) {
            "تم مسح المفتاح"
        } else {
            getApplication<Application>().getString(R.string.settings_api_cleared)
        }
        _uiState.update {
            it.copy(
                hasApiKey = false,
                savedKeyMasked = "",
                apiKeyEndpointLabel = "",
                apiKeySaveMessage = msg,
                apiKeySaveIsError = false,
                apiKeyTestResult = null
            )
        }
    }

    fun testApiKey(candidateInput: String, modelCandidate: String = _uiState.value.geminiModelId) {
        val cleanedInput = ApiKeyStore.cleanKeyInput(candidateInput)
        val keyToTest = cleanedInput.ifEmpty { apiKeyStore.getApiKey().orEmpty() }
        val modelToTest = GeminiColoristClient.sanitizeModelId(modelCandidate)
        testKeyJob?.cancel()
        _uiState.update { it.copy(isTestingApiKey = true, apiKeyTestResult = null) }
        testKeyJob = viewModelScope.launch {
            val result = geminiClient.testApiKey(keyToTest, modelId = modelToTest)
            _uiState.update {
                it.copy(
                    isTestingApiKey = false,
                    apiKeyTestResult = result
                )
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        apiKeyStore.saveLanguage(language)
        _uiState.update { it.copy(appLanguage = language) }
    }

    fun clearErrorBanner() {
        _uiState.update { it.copy(errorBanner = null) }
    }

    private fun isExportActive(): Boolean {
        val st = _uiState.value.exportState
        return st is ExportUiState.Running || st is ExportUiState.SavingToGallery
    }

    private fun buildLiveEffects(): List<Effect> {
        val effects = mutableListOf<Effect>()
        val ratio = _uiState.value.aspectRatio.ratio
        if (ratio != null) {
            effects += Presentation.createForAspectRatio(
                ratio,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        }
        effects += liveGlEffect
        return effects
    }

    private fun attachLiveEffectsToPlayer(
        uri: Uri,
        seekPositionMs: Long,
        autoPlay: Boolean
    ) {
        runCatching {
            val state = _uiState.value
            val durationMs = state.analysisResult?.metadata?.durationMs ?: 0L
            val mediaBuilder = MediaItem.Builder().setUri(uri)
            if (state.trimRange.hasActiveTrim(durationMs)) {
                mediaBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(state.trimRange.startMs.coerceAtLeast(0L))
                        .setEndPositionMs(state.trimRange.endMs.coerceAtMost(durationMs))
                        .build()
                )
            }

            player.stop()
            player.setVideoEffects(buildLiveEffects())
            player.setMediaItem(mediaBuilder.build())
            player.volume = if (state.isMuted || state.audioMode == VideoAudioMode.MUTE_AUDIO) 0f else 1f
            player.prepare()
            if (seekPositionMs > 0L) {
                player.seekTo(seekPositionMs)
            }
            player.playWhenReady = autoPlay
        }
    }

    private fun reattachPreviewPlayerAfterExport() {
        playerDetachedForExport = false
        val uri = _uiState.value.selectedVideoUri ?: return
        syncRenderState()
        attachLiveEffectsToPlayer(uri, seekPositionMs = savedPosBeforeExportMs, autoPlay = false)
    }

    private fun isArabicActive(): Boolean {
        return when (_uiState.value.appLanguage) {
            AppLanguage.ARABIC -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> Locale.getDefault().language.equals("ar", ignoreCase = true)
        }
    }

    private fun syncRenderState(triggerPausedRedraw: Boolean = false) {
        val s = _uiState.value
        renderStateRef.set(
            GradingRenderState(
                params = s.gradingParams,
                lutPreset = s.lutPreset,
                lutIntensity = s.lutIntensity,
                splitEnabled = s.compareSplitEnabled && !s.holdOriginal && !s.isExportPreviewMode,
                splitPosition = s.splitPosition,
                bypass = s.holdOriginal && !s.isExportPreviewMode,
                hdrToneSafe = s.analysisResult?.metadata?.isHdr == true
            )
        )
        if (triggerPausedRedraw &&
            !playerDetachedForExport &&
            !player.isPlaying &&
            player.playbackState == Player.STATE_READY
        ) {
            val now = System.currentTimeMillis()
            if (now - lastPausedRedrawMs > 45L) {
                lastPausedRedrawMs = now
                player.seekTo(player.currentPosition)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        directQueueRunner.cancel()
        _uiState.value.imageStudio.preview?.let { p ->
            runCatching {
                if (!p.originalBitmap.isRecycled) p.originalBitmap.recycle()
                if (!p.compressedBitmap.isRecycled) p.compressedBitmap.recycle()
            }
        }
        player.release()
    }
}
