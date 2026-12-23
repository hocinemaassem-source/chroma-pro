package com.chromapro.studio.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.R
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoCodec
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
    maskedApiKeyPreview: String,
    onPickVideo: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onApplyLook: (ColorGradingParams) -> Unit,
    onResetGrading: () -> Unit,
    onToggleCompare: () -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldOriginalChange: (Boolean) -> Unit,
    onOpenExport: () -> Unit,
    onDismissExport: () -> Unit,
    onSelectExportPreset: (ExportPresetId) -> Unit,
    onUpdateCustomExport: (TargetResolution?, Float?, VideoCodec?) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareVideo: (Uri) -> Unit,
    onOpenVideo: (Uri) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismissError: () -> Unit
) {
    Scaffold(
        containerColor = ChromaColors.Obsidian,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ChromaColors.Obsidian,
                    titleContentColor = ChromaColors.TextPrimary
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = ChromaColors.CyanAccent
                        )
                        Text(
                            text = stringResource(R.string.studio_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChromaColors.TextSecondary
                        )
                    }
                },
                actions = {
                    if (state.selectedVideoUri != null) {
                        TextButton(onClick = onPickVideo) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = ChromaColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_change_video),
                                color = ChromaColors.TextSecondary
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
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.action_export))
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
                VideoPreviewViewport(
                    player = player,
                    compareSplitEnabled = state.compareSplitEnabled,
                    splitPosition = state.splitPosition,
                    holdOriginal = state.holdOriginal,
                    onToggleCompare = onToggleCompare,
                    onSplitPositionChange = onSplitPositionChange,
                    onHoldOriginalChange = onHoldOriginalChange
                )

                state.analysisResult?.let { analysis ->
                    TechnicalMetadataRow(metadata = analysis.metadata)
                }

                GradingControlsPanel(
                    state = state,
                    onSelectTab = onSelectTab,
                    onRunAiGrade = onRunAiGrade,
                    onRunOfflineGrade = onRunOfflineGrade,
                    onUpdateParams = onUpdateParams,
                    onApplyLook = onApplyLook,
                    onReset = onResetGrading
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (state.showExportSheet) {
        ExportBottomSheet(
            exportConfig = state.exportConfig,
            exportState = state.exportState,
            durationMs = state.analysisResult?.metadata?.durationMs ?: 0L,
            onSelectPreset = onSelectExportPreset,
            onUpdateCustom = onUpdateCustomExport,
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
            maskedKeyPreview = maskedApiKeyPreview,
            selectedLanguage = state.appLanguage,
            onSaveApiKey = onSaveApiKey,
            onClearApiKey = onClearApiKey,
            onSelectLanguage = onSelectLanguage,
            onDismiss = onDismissSettings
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
