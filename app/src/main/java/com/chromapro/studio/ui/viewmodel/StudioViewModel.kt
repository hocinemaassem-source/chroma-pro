package com.chromapro.studio.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.ai.HybridColoristEngine
import com.chromapro.studio.gl.ChromaColorGlEffect
import com.chromapro.studio.gl.GradingRenderState
import com.chromapro.studio.media.ExportCoordinator
import com.chromapro.studio.media.ExportJobRequest
import com.chromapro.studio.media.VideoExportManager
import com.chromapro.studio.media.VideoMetadataAnalyzer
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.security.ApiKeyStore
import com.chromapro.studio.security.CrashReporter
import com.chromapro.studio.security.CustomPresetStore
import com.chromapro.studio.security.CustomUserPreset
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
    private val geminiClient = GeminiColoristClient()
    private val metadataAnalyzer = VideoMetadataAnalyzer(application)
    private val hybridColorist = HybridColoristEngine(application, geminiClient)
    private val directExportManager = VideoExportManager(application)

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
            appLanguage = apiKeyStore.getLanguage(),
            customPresets = customPresetStore.loadAll(),
            lastCrashLog = CrashReporter.getLastCrashLog(application)
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var gradeJob: Job? = null
    private var testKeyJob: Job? = null
    private var lastPausedRedrawMs: Long = 0L
    private var savedPosBeforeExportMs: Long = 0L
    private var playerDetachedForExport: Boolean = false

    init {
        observeExportServiceState()
    }

    private fun observeExportServiceState() {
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
    }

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
        if (isExportActive()) {
            ExportCoordinator.cancel(app)
        } else {
            ExportCoordinator.resetToIdle()
        }
        playerDetachedForExport = false

        _uiState.update {
            it.copy(
                selectedVideoUri = uri,
                analysisResult = null,
                isAnalyzingVideo = true,
                isGrading = false,
                gradingParams = ColorGradingParams.Neutral,
                lutPreset = CinematicLutPreset.NONE,
                lutIntensity = 0.75f,
                aspectRatio = AspectRatioOption.ORIGINAL,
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

    fun saveCustomPreset(name: String) {
        val s = _uiState.value
        val preset = CustomUserPreset(
            name = name.trim().ifEmpty { "Studio Look" },
            params = s.gradingParams.sanitized(),
            lutPresetId = s.lutPreset.name,
            lutIntensity = s.lutIntensity,
            aspectRatioId = s.aspectRatio.name
        )
        val updated = customPresetStore.savePreset(preset)
        _uiState.update { it.copy(customPresets = updated) }
    }

    fun applyCustomPreset(preset: CustomUserPreset) {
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
        _uiState.update {
            it.copy(
                gradingParams = ColorGradingParams.Neutral,
                lutPreset = CinematicLutPreset.NONE,
                lutIntensity = 0.75f,
                aspectRatio = AspectRatioOption.ORIGINAL,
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
        player.volume = if (newMuted) 0f else 1f
        _uiState.update { it.copy(isMuted = newMuted) }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    /**
     * Opens the Export bottom sheet WITHOUT pausing, blocking, or detaching ExoPlayer.
     */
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
        ExportCoordinator.resetToIdle()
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
     * Cleanly releases ExoPlayer's EGL context & hardware decoder BEFORE starting Transformer
     * inside ExportForegroundService. If Android 14–17 / ColorOS restricts the Foreground Service,
     * automatically falls back to running Media3 Transformer directly on Dispatchers.Main.
     */
    fun startHardwareExport() {
        val state = _uiState.value
        val sourceUri = state.selectedVideoUri ?: return
        val metadata = state.analysisResult?.metadata ?: return

        // 1. Detach preview EGL context & hardware decoder cleanly before Transformer starts
        savedPosBeforeExportMs = player.currentPosition.coerceAtLeast(0L)
        playerDetachedForExport = true
        runCatching {
            player.pause()
            player.stop()
            player.clearMediaItems()
            player.setVideoEffects(emptyList())
        }

        _uiState.update {
            it.copy(
                showExportSheet = true,
                isExportPreviewMode = false,
                exportErrorDialogDetails = null,
                exportState = ExportUiState.Running(0)
            )
        }

        val request = ExportJobRequest(
            sourceUri = sourceUri,
            metadata = metadata,
            gradingParams = state.gradingParams.sanitized(),
            lutPreset = state.lutPreset,
            lutIntensity = state.lutIntensity,
            aspectRatio = state.aspectRatio,
            exportConfig = state.exportConfig
        )

        // 2. Brief Main-thread breather so Adreno finishes destroying ExoPlayer's EGL context
        viewModelScope.launch(Dispatchers.Main) {
            delay(180L)
            ExportCoordinator.start(
                context = getApplication(),
                request = request,
                onDirectMainFallback = { req -> runDirectMainThreadExport(req) }
            )
        }
    }

    private fun runDirectMainThreadExport(request: ExportJobRequest) {
        viewModelScope.launch(Dispatchers.Main) {
            directExportManager.startExport(
                scope = viewModelScope,
                sourceUri = request.sourceUri,
                metadata = request.metadata,
                gradingParams = request.gradingParams,
                lutPreset = request.lutPreset,
                lutIntensity = request.lutIntensity,
                aspectRatio = request.aspectRatio,
                exportConfig = request.exportConfig,
                onProgress = { pct ->
                    ExportCoordinator.updateState(ExportUiState.Running(pct))
                },
                onSaving = {
                    ExportCoordinator.updateState(ExportUiState.SavingToGallery)
                },
                onCompleted = { saved ->
                    ExportCoordinator.updateState(
                        ExportUiState.Completed(
                            savedUri = saved.uri,
                            fileName = saved.displayName,
                            fileSizeBytes = saved.sizeBytes
                        )
                    )
                },
                onError = { userMsg, details ->
                    ExportCoordinator.updateState(
                        ExportUiState.Failed(
                            message = userMsg,
                            technicalDetails = details
                        )
                    )
                }
            )
        }
    }

    fun cancelExport() {
        directExportManager.cancel()
        ExportCoordinator.cancel(getApplication())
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
                "تم حفظ المفتاح بنجاح ✓"
            } else {
                app.getString(com.chromapro.studio.R.string.settings_api_saved_ok)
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

    fun clearApiKey() {
        apiKeyStore.clearApiKey()
        val msg = if (isArabicActive()) {
            "تم مسح المفتاح"
        } else {
            getApplication<Application>().getString(com.chromapro.studio.R.string.settings_api_cleared)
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

    fun testApiKey(candidateInput: String) {
        val cleanedInput = ApiKeyStore.cleanKeyInput(candidateInput)
        val keyToTest = cleanedInput.ifEmpty { apiKeyStore.getApiKey().orEmpty() }
        testKeyJob?.cancel()
        _uiState.update { it.copy(isTestingApiKey = true, apiKeyTestResult = null) }
        testKeyJob = viewModelScope.launch {
            val result = geminiClient.testApiKey(keyToTest)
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
            player.stop()
            player.setVideoEffects(buildLiveEffects())
            player.setMediaItem(MediaItem.fromUri(uri))
            player.volume = if (_uiState.value.isMuted) 0f else 1f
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
        directExportManager.cancel()
        player.release()
    }
}
