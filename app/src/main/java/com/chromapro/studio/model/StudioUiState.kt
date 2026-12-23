package com.chromapro.studio.model

import android.net.Uri
import com.chromapro.studio.ai.ApiKeyTestResult
import com.chromapro.studio.security.CustomUserPreset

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
    FRAMING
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
        val fileSizeBytes: Long
    ) : ExportUiState
    data class Failed(
        val message: String,
        val technicalDetails: String = message
    ) : ExportUiState
}

data class StudioUiState(
    val selectedVideoUri: Uri? = null,
    val analysisResult: VideoAnalysisResult? = null,
    val isAnalyzingVideo: Boolean = false,
    val isGrading: Boolean = false,
    val gradingParams: ColorGradingParams = ColorGradingParams.Neutral,
    val lutPreset: CinematicLutPreset = CinematicLutPreset.NONE,
    val lutIntensity: Float = 0.75f,
    val aspectRatio: AspectRatioOption = AspectRatioOption.ORIGINAL,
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
    val showSettingsDialog: Boolean = false,
    val isTestingApiKey: Boolean = false,
    val apiKeyTestResult: ApiKeyTestResult? = null,
    val hasApiKey: Boolean = false,
    val savedKeyMasked: String = "",
    val apiKeyEndpointLabel: String = "",
    val apiKeySaveMessage: String? = null,
    val apiKeySaveIsError: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val errorBanner: String? = null,
    val lastCrashLog: String? = null
)
