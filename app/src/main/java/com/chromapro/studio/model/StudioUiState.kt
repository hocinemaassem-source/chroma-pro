package com.chromapro.studio.model

import android.net.Uri
import com.chromapro.studio.ai.ApiKeyTestResult
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.media.ExportQueueSnapshot
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.ExportHistoryEntry

enum class HomeTab {
    VIDEO,
    IMAGES,
    HISTORY
}

enum class GradingSource {
    NONE,
    GEMINI_AI,
    OFFLINE_HISTOGRAM,
    MANUAL
}

enum class StudioTab {
    AI_BRAIN,
    COLOR_TONE,
    LUTS_PRESETS,
    TRIM_AUDIO
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ARABIC("ar")
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Running(val progressPercent: Int) : ExportUiState
    data object SavingToGallery : ExportUiState
    data class Completed(
        val savedUri: Uri,
        val fileName: String,
        val fileSizeBytes: Long,
        val mimeType: String = "video/mp4"
    ) : ExportUiState
    data class Failed(
        val message: String,
        val technicalDetails: String = message
    ) : ExportUiState
}

data class ImageStudioUiState(
    val selectedImages: List<SelectedImageItem> = emptyList(),
    val activeIndex: Int = 0,
    val config: ImageOptimizeConfig = ImageOptimizeConfig(),
    val preview: ImagePreviewComparison? = null,
    val isInspectingImages: Boolean = false,
    val isBuildingPreview: Boolean = false,
    val isAiTuningPhoto: Boolean = false,
    val photoAiSource: GradingSource = GradingSource.NONE,
    val photoAiFallbackReason: String? = null,
    val splitPosition: Float = 0.5f,
    val heifSupported: Boolean = false,
    val lastSavedBatchUris: List<Uri> = emptyList(),
    val statusBanner: String? = null
) {
    val activeImage: SelectedImageItem?
        get() = selectedImages.getOrNull(activeIndex)
}

data class StudioUiState(
    val homeTab: HomeTab = HomeTab.VIDEO,
    // Video Studio state
    val selectedVideoUri: Uri? = null,
    val analysisResult: VideoAnalysisResult? = null,
    val isAnalyzingVideo: Boolean = false,
    val isGrading: Boolean = false,
    val isCapturingFrame: Boolean = false,
    val gradingParams: ColorGradingParams = ColorGradingParams.Neutral,
    val lutPreset: CinematicLutPreset = CinematicLutPreset.NONE,
    val lutIntensity: Float = 0.75f,
    val aspectRatio: AspectRatioOption = AspectRatioOption.ORIGINAL,
    val trimRange: VideoTrimRange = VideoTrimRange(),
    val audioMode: VideoAudioMode = VideoAudioMode.KEEP_AUDIO,
    val showLiveHistogramOverlay: Boolean = false,
    val customPresets: List<CustomUserPreset> = emptyList(),
    val gradingSource: GradingSource = GradingSource.NONE,
    val fallbackReason: String? = null,
    val compareSplitEnabled: Boolean = false,
    val splitPosition: Float = 0.5f,
    val holdOriginal: Boolean = false,
    val isMuted: Boolean = false,
    val activeTab: StudioTab = StudioTab.AI_BRAIN,
    val exportConfig: ExportConfig = ExportConfig.forPreset(ExportPresetId.TIKTOK_REELS),
    val exportState: ExportUiState = ExportUiState.Idle,
    val showExportSheet: Boolean = false,
    val isExportPreviewMode: Boolean = false,
    val exportErrorDialogDetails: String? = null,
    // Image Studio state
    val imageStudio: ImageStudioUiState = ImageStudioUiState(),
    // Queue & History state
    val showQueueSheet: Boolean = false,
    val queueSnackbarMessage: String? = null,
    val queueSnapshot: ExportQueueSnapshot = ExportQueueSnapshot(),
    val exportHistory: List<ExportHistoryEntry> = emptyList(),
    // Settings & Vault state
    val showSettingsDialog: Boolean = false,
    val isTestingApiKey: Boolean = false,
    val apiKeyTestResult: ApiKeyTestResult? = null,
    val hasApiKey: Boolean = false,
    val savedKeyMasked: String = "",
    val apiKeyEndpointLabel: String = "",
    val apiKeySaveMessage: String? = null,
    val apiKeySaveIsError: Boolean = false,
    val geminiModelId: String = GeminiColoristClient.DEFAULT_MODEL_ID,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val errorBanner: String? = null,
    val lastCrashLog: String? = null
)
