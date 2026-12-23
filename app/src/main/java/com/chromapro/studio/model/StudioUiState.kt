package com.chromapro.studio.model

import android.net.Uri

enum class GradingSource {
    NONE,
    GEMINI_AI,
    OFFLINE_HISTOGRAM,
    MANUAL
}

enum class StudioTab {
    AI_BRAIN,
    COLOR_TONE,
    DETAIL_LOOKS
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
    data class Failed(val message: String) : ExportUiState
}

data class StudioUiState(
    val selectedVideoUri: Uri? = null,
    val analysisResult: VideoAnalysisResult? = null,
    val isAnalyzingVideo: Boolean = false,
    val isGrading: Boolean = false,
    val gradingStatusMessage: String? = null,
    val gradingParams: ColorGradingParams = ColorGradingParams.Neutral,
    val gradingSource: GradingSource = GradingSource.NONE,
    val fallbackReason: String? = null,
    val compareSplitEnabled: Boolean = false,
    val splitPosition: Float = 0.5f,
    val holdOriginal: Boolean = false,
    val activeTab: StudioTab = StudioTab.AI_BRAIN,
    val exportConfig: ExportConfig = ExportConfig.forPreset(ExportPresetId.TIKTOK_REELS),
    val exportState: ExportUiState = ExportUiState.Idle,
    val showExportSheet: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val hasApiKey: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val errorBanner: String? = null
)
