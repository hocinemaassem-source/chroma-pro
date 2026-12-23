package com.chromapro.studio.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.R
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.LiveLumaEstimator
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.ui.components.ExportBottomSheet
import com.chromapro.studio.ui.components.GradingControlsPanel
import com.chromapro.studio.ui.components.SettingsDialog
import com.chromapro.studio.ui.components.TechnicalMetadataRow
import com.chromapro.studio.ui.components.VideoPreviewViewport
import com.chromapro.studio.ui.theme.ChromaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    state: StudioUiState,
    player: ExoPlayer,
    onPickVideo: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onSelectLut: (CinematicLutPreset) -> Unit,
    onLutIntensityChange: (Float) -> Unit,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onApplyCustomPreset: (CustomUserPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onResetGrading: () -> Unit,
    onToggleCompare: () -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldOriginalChange: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onOpenExport: () -> Unit,
    onEnterExportPreview: () -> Unit,
    onExitExportPreview: (Boolean) -> Unit,
    onDismissExport: () -> Unit,
    onDismissExportErrorDialog: () -> Unit,
    onSelectExportPreset: (ExportPresetId) -> Unit,
    onUpdateCustomExport: (TargetResolution?, Float?, VideoCodec?) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareVideo: (Uri) -> Unit,
    onOpenVideo: (Uri) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSaveApiKey: (String) -> Boolean,
    onClearApiKey: () -> Unit,
    onTestApiKey: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismissError: () -> Unit,
    onClearLastCrashLog: () -> Unit
) {
    val liveLumaReading = remember(
        state.analysisResult,
        state.gradingParams,
        state.lutPreset,
        state.lutIntensity
    ) {
        state.analysisResult?.let { analysis ->
            LiveLumaEstimator.estimate(
                baseMeanLuma = analysis.histogramStats.meanLuma,
                baseP95 = analysis.histogramStats.lumaP95,
                params = state.gradingParams,
                lutPreset = state.lutPreset,
                lutIntensity = state.lutIntensity
            )
        }
    }

    Scaffold(
        containerColor = ChromaColors.Obsidian,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ChromaColors.Obsidian,
                    titleContentColor = ChromaColors.TextPrimary
                ),
                title = {
                    Column(modifier = Modifier.padding(end = 6.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = ChromaColors.CyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.studio_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = ChromaColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (state.selectedVideoUri != null) {
                        IconButton(onClick = onPickVideo) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = stringResource(R.string.action_change_video),
                                tint = ChromaColors.TextSecondary
                            )
                        }
                        Button(
                            onClick = onOpenExport,
                            enabled = state.analysisResult != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChromaColors.CyanAccent,
                                contentColor = ChromaColors.Obsidian
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_export),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = if (state.hasApiKey) ChromaColors.CyanAccent else ChromaColors.AmberAccent
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.errorBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ChromaColors.RoseAccent.copy(alpha = 0.16f))
                        .border(1.dp, ChromaColors.RoseAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.errorBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChromaColors.RoseAccent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = ChromaColors.RoseAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (state.selectedVideoUri == null) {
                EmptyStudioWelcome(onPickVideo = onPickVideo)
            } else {
                // Export Preview Banner when reviewing final grade & framing before saving
                if (state.isExportPreviewMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChromaColors.CyanMuted.copy(alpha = 0.35f))
                            .border(1.dp, ChromaColors.CyanAccent, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.export_preview_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChromaColors.CyanAccent
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExitExportPreview(true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.action_back_to_export), maxLines = 1)
                            }
                            Button(
                                onClick = onStartExport,
                                modifier = Modifier.weight(1.2f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChromaColors.CyanAccent,
                                    contentColor = ChromaColors.Obsidian
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.export_start), maxLines = 1)
                            }
                        }
                    }
                }

                VideoPreviewViewport(
                    player = player,
                    compareSplitEnabled = state.compareSplitEnabled && !state.isExportPreviewMode,
                    splitPosition = state.splitPosition,
                    holdOriginal = state.holdOriginal && !state.isExportPreviewMode,
                    isMuted = state.isMuted,
                    liveLumaReading = liveLumaReading,
                    onToggleCompare = onToggleCompare,
                    onSplitPositionChange = onSplitPositionChange,
                    onHoldOriginalChange = onHoldOriginalChange,
                    onToggleMute = onToggleMute
                )

                state.analysisResult?.let { analysis ->
                    TechnicalMetadataRow(metadata = analysis.metadata)
                }

                if (!state.isExportPreviewMode) {
                    GradingControlsPanel(
                        state = state,
                        onSelectTab = onSelectTab,
                        onRunAiGrade = onRunAiGrade,
                        onRunOfflineGrade = onRunOfflineGrade,
                        onUpdateParams = onUpdateParams,
                        onSelectLut = onSelectLut,
                        onLutIntensityChange = onLutIntensityChange,
                        onSelectAspectRatio = onSelectAspectRatio,
                        onSaveCustomPreset = onSaveCustomPreset,
                        onApplyCustomPreset = onApplyCustomPreset,
                        onDeleteCustomPreset = onDeleteCustomPreset,
                        onReset = onResetGrading
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (state.showExportSheet) {
        val meta = state.analysisResult?.metadata
        ExportBottomSheet(
            exportConfig = state.exportConfig,
            exportState = state.exportState,
            aspectRatio = state.aspectRatio,
            sourceWidth = meta?.displayWidth ?: 1920,
            sourceHeight = meta?.displayHeight ?: 1080,
            durationMs = meta?.durationMs ?: 0L,
            onSelectPreset = onSelectExportPreset,
            onUpdateCustom = onUpdateCustomExport,
            onPreviewExport = onEnterExportPreview,
            onStartExport = onStartExport,
            onCancelExport = onCancelExport,
            onShareVideo = onShareVideo,
            onOpenVideo = onOpenVideo,
            onDismiss = onDismissExport
        )
    }

    if (state.showSettingsDialog) {
        SettingsDialog(
            hasApiKey = state.hasApiKey,
            savedKeyMasked = state.savedKeyMasked,
            storedEndpointLabel = state.apiKeyEndpointLabel,
            saveStatusMessage = state.apiKeySaveMessage,
            saveStatusIsError = state.apiKeySaveIsError,
            isTestingKey = state.isTestingApiKey,
            apiKeyTestResult = state.apiKeyTestResult,
            selectedLanguage = state.appLanguage,
            onSaveApiKey = onSaveApiKey,
            onClearApiKey = onClearApiKey,
            onTestApiKey = onTestApiKey,
            onSelectLanguage = onSelectLanguage,
            onDismiss = onDismissSettings
        )
    }

    // Copyable Export Error Dialog (never crashes on shader/codec failure)
    if (!state.exportErrorDialogDetails.isNullOrBlank()) {
        val clipboardManager = LocalClipboardManager.current
        var copied by remember(state.exportErrorDialogDetails) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = onDismissExportErrorDialog,
            containerColor = ChromaColors.SurfaceDark,
            titleContentColor = ChromaColors.RoseAccent,
            textContentColor = ChromaColors.TextPrimary,
            title = {
                Text(
                    text = stringResource(R.string.export_error_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChromaColors.Obsidian)
                        .border(1.dp, ChromaColors.RoseAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = state.exportErrorDialogDetails,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChromaColors.TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(state.exportErrorDialogDetails))
                        copied = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChromaColors.CyanAccent,
                        contentColor = ChromaColors.Obsidian
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (copied) R.string.action_copied else R.string.action_copy_error)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExportErrorDialog) {
                    Text(text = stringResource(R.string.action_close))
                }
            }
        )
    }

    // Global Crash Catcher (Black Box) AlertDialog shown automatically on next launch
    if (!state.lastCrashLog.isNullOrBlank()) {
        val clipboardManager = LocalClipboardManager.current
        var copiedCrash by remember(state.lastCrashLog) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { /* Keep visible until user copies or clears */ },
            containerColor = ChromaColors.SurfaceDark,
            titleContentColor = ChromaColors.AmberAccent,
            textContentColor = ChromaColors.TextPrimary,
            title = {
                Text(
                    text = stringResource(R.string.crash_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChromaColors.Obsidian)
                        .border(1.dp, ChromaColors.AmberAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = state.lastCrashLog,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChromaColors.TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(state.lastCrashLog))
                        copiedCrash = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChromaColors.CyanAccent,
                        contentColor = ChromaColors.Obsidian
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (copiedCrash) R.string.action_copied else R.string.action_copy_error)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onClearLastCrashLog) {
                    Text(
                        text = stringResource(R.string.action_clear),
                        color = ChromaColors.RoseAccent
                    )
                }
            }
        )
    }
}

@Composable
private fun EmptyStudioWelcome(onPickVideo: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 36.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(ChromaColors.SurfaceCard, ChromaColors.SurfaceDark)
                )
            )
            .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(24.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(ChromaColors.CyanMuted.copy(alpha = 0.45f))
                .border(1.5.dp, ChromaColors.CyanAccent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = ChromaColors.CyanAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Text(
            text = stringResource(R.string.empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = ChromaColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = stringResource(R.string.empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = ChromaColors.TextSecondary,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onPickVideo,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ChromaColors.CyanAccent,
                contentColor = ChromaColors.Obsidian
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_import_video),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ChromaColors.Obsidian.copy(alpha = 0.65f))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = ChromaColors.EmeraldAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.empty_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = ChromaColors.TextSecondary
            )
        }
    }
}
