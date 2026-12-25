package com.chromapro.studio.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.ui.theme.ChromaColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportBottomSheet(
    exportConfig: ExportConfig,
    exportState: ExportUiState,
    aspectRatio: AspectRatioOption,
    audioMode: VideoAudioMode,
    sourceWidth: Int,
    sourceHeight: Int,
    effectiveDurationMs: Long,
    onSelectPreset: (ExportPresetId) -> Unit,
    onUpdateCustom: (TargetResolution?, Float?, VideoCodec?) -> Unit,
    onPreviewExport: () -> Unit,
    onStartExport: () -> Unit,
    onQueueExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareMedia: (Uri, String) -> Unit,
    onOpenMedia: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isBusy = exportState is ExportUiState.Running || exportState is ExportUiState.SavingToGallery
    val isAudioOnly = audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = ChromaColors.SurfaceDark,
        contentColor = ChromaColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.export_title),
                style = MaterialTheme.typography.titleLarge,
                color = ChromaColors.TextPrimary
            )
            Text(
                text = stringResource(if (isAudioOnly) R.string.audio_extract_note else R.string.export_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = ChromaColors.TextSecondary
            )

            when (exportState) {
                is ExportUiState.Running -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChromaColors.SurfaceCard)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.export_in_progress, exportState.progressPercent),
                            style = MaterialTheme.typography.titleMedium,
                            color = ChromaColors.CyanAccent
                        )
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ChromaColors.CyanAccent,
                            trackColor = ChromaColors.BorderSubtle
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = stringResource(R.string.action_cancel))
                        }
                    }
                }

                is ExportUiState.SavingToGallery -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChromaColors.SurfaceCard)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.export_saving),
                            style = MaterialTheme.typography.titleMedium,
                            color = ChromaColors.AmberAccent
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = ChromaColors.AmberAccent,
                            trackColor = ChromaColors.BorderSubtle
                        )
                    }
                }

                is ExportUiState.Completed -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChromaColors.SurfaceCard)
                            .border(1.dp, ChromaColors.EmeraldAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ChromaColors.EmeraldAccent
                            )
                            Text(
                                text = stringResource(R.string.export_complete),
                                style = MaterialTheme.typography.titleMedium,
                                color = ChromaColors.EmeraldAccent
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.export_size_summary,
                                exportState.fileName,
                                ExportConfig.formatBytes(exportState.fileSizeBytes)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChromaColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onShareMedia(exportState.savedUri, exportState.mimeType) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChromaColors.CyanAccent,
                                    contentColor = ChromaColors.Obsidian
                                )
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_share))
                            }
                            OutlinedButton(
                                onClick = { onOpenMedia(exportState.savedUri, exportState.mimeType) },
                                modifier = Modifier.weight(0.8f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_open_gallery))
                            }
                        }
                    }
                }

                is ExportUiState.Failed, ExportUiState.Idle -> {
                    if (exportState is ExportUiState.Failed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ChromaColors.RoseAccent.copy(alpha = 0.14f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = ChromaColors.RoseAccent
                            )
                            Text(
                                text = stringResource(R.string.export_failed, exportState.message),
                                style = MaterialTheme.typography.bodySmall,
                                color = ChromaColors.RoseAccent
                            )
                        }
                    }

                    if (!isAudioOnly) {
                        val presets = listOf(
                            Triple(ExportPresetId.MASTER_PRO, R.string.export_preset_master, R.string.export_preset_master_desc),
                            Triple(ExportPresetId.TIKTOK_REELS, R.string.export_preset_tiktok, R.string.export_preset_tiktok_desc),
                            Triple(ExportPresetId.YOUTUBE_HD, R.string.export_preset_youtube, R.string.export_preset_youtube_desc),
                            Triple(ExportPresetId.WHATSAPP_SMART, R.string.export_preset_whatsapp, R.string.export_preset_whatsapp_desc),
                            Triple(ExportPresetId.CUSTOM, R.string.export_preset_custom, R.string.export_preset_custom_desc)
                        )

                        presets.forEach { (presetId, titleRes, descRes) ->
                            val selected = exportConfig.presetId == presetId
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) ChromaColors.CyanMuted.copy(alpha = 0.35f)
                                        else ChromaColors.SurfaceCard
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) ChromaColors.CyanAccent else ChromaColors.BorderSubtle,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectPreset(presetId) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(titleRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ChromaColors.CyanAccent else ChromaColors.TextPrimary
                                )
                                Text(
                                    text = stringResource(descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChromaColors.TextSecondary
                                )
                            }
                        }

                        if (exportConfig.presetId == ExportPresetId.CUSTOM) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ChromaColors.SurfaceElevated)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.export_resolution),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TargetResolution.entries.forEach { res ->
                                        FilterChip(
                                            selected = exportConfig.resolution == res,
                                            onClick = { onUpdateCustom(res, null, null) },
                                            label = { Text(res.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ChromaColors.CyanMuted,
                                                selectedLabelColor = ChromaColors.CyanAccent
                                            )
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.export_codec),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VideoCodec.entries.forEach { codec ->
                                        FilterChip(
                                            selected = exportConfig.codec == codec,
                                            onClick = { onUpdateCustom(null, null, codec) },
                                            label = { Text(codec.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ChromaColors.CyanMuted,
                                                selectedLabelColor = ChromaColors.CyanAccent
                                            )
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.export_bitrate, exportConfig.videoBitrateMbps),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Slider(
                                    value = exportConfig.videoBitrateMbps,
                                    onValueChange = { onUpdateCustom(null, it, null) },
                                    valueRange = 1.5f..40f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = ChromaColors.CyanAccent,
                                        activeTrackColor = ChromaColors.CyanAccent
                                    )
                                )
                            }
                        }

                        val resolvedDims = exportConfig.resolveTargetDimensions(sourceWidth, sourceHeight, aspectRatio)
                        val outW = resolvedDims?.first ?: sourceWidth
                        val outH = resolvedDims?.second ?: sourceHeight
                        val estimatedBytes = exportConfig.estimateOutputSizeBytes(effectiveDurationMs)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.framing_output_dims, outW, outH) + " (${aspectRatio.shortLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChromaColors.CyanAccent
                            )
                            if (estimatedBytes > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.export_estimated_size,
                                        ExportConfig.formatBytes(estimatedBytes)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChromaColors.AmberAccent
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPreviewExport,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.action_preview_export), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onQueueExport,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.export_add_to_queue), maxLines = 1)
                            }
                        }
                    }

                    Button(
                        onClick = onStartExport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChromaColors.CyanAccent,
                            contentColor = ChromaColors.Obsidian
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isAudioOnly) R.string.export_start_audio else R.string.export_start
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
