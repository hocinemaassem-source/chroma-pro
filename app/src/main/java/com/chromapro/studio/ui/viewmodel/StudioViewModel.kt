package com.chromapro.studio.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.ai.HybridColoristEngine
import com.chromapro.studio.gl.ChromaColorGlEffect
import com.chromapro.studio.gl.GradingRenderState
import com.chromapro.studio.media.VideoExportManager
import com.chromapro.studio.media.VideoMetadataAnalyzer
import com.chromapro.studio.model.AppLanguage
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
import kotlinx.coroutines.Job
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
    private val metadataAnalyzer = VideoMetadataAnalyzer(application)
    private val hybridColorist = HybridColoristEngine(application)
    private val exportManager = VideoExportManager(application)

    private val renderStateRef = AtomicReference(GradingRenderState())
    private val liveGlEffect = ChromaColorGlEffect.forLivePreview(renderStateRef)

    val player: ExoPlayer = ExoPlayer.Builder(application).build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
        setVideoEffects(listOf(liveGlEffect))
    }

    private val _uiState = MutableStateFlow(
        StudioUiState(
            hasApiKey = apiKeyStore.hasApiKey(),
            appLanguage = apiKeyStore.getLanguage()
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var gradeJob: Job? = null
    private var lastPausedRedrawMs: Long = 0L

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
        exportManager.cancel()

        _uiState.update {
            it.copy(
                selectedVideoUri = uri,
                analysisResult = null,
                isAnalyzingVideo = true,
                isGrading = false,
                gradingParams = ColorGradingParams.Neutral,
                gradingSource = GradingSource.NONE,
                fallbackReason = null,
                compareSplitEnabled = false,
                splitPosition = 0.5f,
                holdOriginal = false,
                exportState = ExportUiState.Idle,
                errorBanner = null
            )
        }
        syncRenderState()

        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true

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

    fun applyStudioLook(look: ColorGradingParams) {
        _uiState.update {
            it.copy(
                gradingParams = look.sanitized(),
                gradingSource = if (look.isIdentity()) GradingSource.NONE else GradingSource.MANUAL,
                fallbackReason = null,
                holdOriginal = false
            )
        }
        syncRenderState(triggerPausedRedraw = true)
    }

    fun resetGrading() {
        applyStudioLook(ColorGradingParams.Neutral)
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

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openExportSheet() {
        _uiState.update { it.copy(showExportSheet = true) }
    }

    fun dismissExportSheet() {
        if (_uiState.value.exportState is ExportUiState.Running ||
            _uiState.value.exportState is ExportUiState.SavingToGallery
        ) {
            return
        }
        _uiState.update { it.copy(showExportSheet = false, exportState = ExportUiState.Idle) }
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

    fun startHardwareExport() {
        val state = _uiState.value
        val sourceUri = state.selectedVideoUri ?: return
        val metadata = state.analysisResult?.metadata ?: return

        player.pause()
        _uiState.update { it.copy(exportState = ExportUiState.Running(0)) }

        exportManager.startExport(
            scope = viewModelScope,
            sourceUri = sourceUri,
            metadata = metadata,
            gradingParams = state.gradingParams,
            exportConfig = state.exportConfig,
            onProgress = { pct ->
                _uiState.update { it.copy(exportState = ExportUiState.Running(pct)) }
            },
            onSaving = {
                _uiState.update { it.copy(exportState = ExportUiState.SavingToGallery) }
            },
            onCompleted = { saved ->
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Completed(
                            savedUri = saved.uri,
                            fileName = saved.displayName,
                            fileSizeBytes = saved.sizeBytes
                        )
                    )
                }
            },
            onError = { err ->
                _uiState.update { it.copy(exportState = ExportUiState.Failed(err)) }
            }
        )
    }

    fun cancelExport() {
        exportManager.cancel()
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun dismissSettings() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun getStoredApiKeyMasked(): String {
        val key = apiKeyStore.getApiKey() ?: return ""
        if (key.length <= 8) return "••••••••"
        return "${key.take(6)}••••••${key.takeLast(4)}"
    }

    fun saveApiKey(newKey: String) {
        apiKeyStore.saveApiKey(newKey)
        _uiState.update { it.copy(hasApiKey = apiKeyStore.hasApiKey()) }
    }

    fun clearApiKey() {
        apiKeyStore.clearApiKey()
        _uiState.update { it.copy(hasApiKey = false) }
    }

    fun setAppLanguage(language: AppLanguage) {
        apiKeyStore.saveLanguage(language)
        _uiState.update { it.copy(appLanguage = language) }
    }

    fun clearErrorBanner() {
        _uiState.update { it.copy(errorBanner = null) }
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
                splitEnabled = s.compareSplitEnabled && !s.holdOriginal,
                splitPosition = s.splitPosition,
                bypass = s.holdOriginal,
                hdrToneSafe = s.analysisResult?.metadata?.isHdr == true
            )
        )
        // When paused, throttled seek-to-current refreshes the Media3 GL frame with new uniforms
        if (triggerPausedRedraw && !player.isPlaying && player.playbackState == Player.STATE_READY) {
            val now = System.currentTimeMillis()
            if (now - lastPausedRedrawMs > 45L) {
                lastPausedRedrawMs = now
                player.seekTo(player.currentPosition)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        exportManager.cancel()
        player.release()
    }
}
