package com.chromapro.studio.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

private data class ExportPresetCardSpec(
    val id: ExportPresetId,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportBottomSheet(
    exportConfig: ExportConfig,
    exportState: ExportUiState,
    aspectRatio: AspectRatioOption,
    audioMode: VideoAudioMode,
    sourceWidth: Int,
    sourceHeight: Int,
    sourceFps: Float,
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
    val displayFps = sourceFps.roundToInt().coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = StudioColors.CardSurface,
        contentColor = StudioColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.export_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = stringResource(if (isAudioOnly) R.string.audio_extract_note else R.string.export_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary
                )
            }

            when (exportState) {
                is ExportUiState.Running -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.status_running),
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.TextPrimary
                            )
                            LtrText(
                                text = "${exportState.progressPercent.coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.ElectricCyan
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = StudioColors.ElectricCyan,
                            trackColor = StudioColors.BorderSubtle
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel_active),
                                color = StudioColors.DestructiveRed,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                is ExportUiState.SavingToGallery -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.WarningAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.export_saving),
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.WarningAmber
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = StudioColors.WarningAmber,
                            trackColor = StudioColors.BorderSubtle
                        )
                    }
                }

                is ExportUiState.Completed -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StudioColors.SuccessGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.export_complete),
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.SuccessGreen
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = exportState.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LtrText(
                                text = ExportConfig.formatBytes(exportState.fileSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.TextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onShareMedia(exportState.savedUri, exportState.mimeType) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.ElectricCyan,
                                    contentColor = StudioColors.OnElectricCyan
                                )
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_share), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenMedia(exportState.savedUri, exportState.mimeType) },
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_open_gallery), maxLines = 1)
                            }
                        }
                    }
                }

                is ExportUiState.Failed, ExportUiState.Idle -> {
                    if (exportState is ExportUiState.Failed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioColors.DestructiveRedContainer)
                                .border(1.dp, StudioColors.DestructiveRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = StudioColors.DestructiveRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.export_failed, exportState.message),
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextPrimary
                            )
                        }
                    }

                    if (!isAudioOnly) {
                        val presets = listOf(
                            ExportPresetCardSpec(
                                ExportPresetId.MASTER_PRO,
                                R.string.export_preset_master,
                                R.string.export_preset_master_desc,
                                Icons.Rounded.HighQuality
                            ),
                            ExportPresetCardSpec(
                                ExportPresetId.TIKTOK_REELS,
                                R.string.export_preset_tiktok,
                                R.string.export_preset_tiktok_desc,
                                Icons.Rounded.Smartphone
                            ),
                            ExportPresetCardSpec(
                                ExportPresetId.YOUTUBE_HD,
                                R.string.export_preset_youtube,
                                R.string.export_preset_youtube_desc,
                                Icons.Rounded.SmartDisplay
                            ),
                            ExportPresetCardSpec(
                                ExportPresetId.WHATSAPP_SMART,
                                R.string.export_preset_whatsapp,
                                R.string.export_preset_whatsapp_desc,
                                Icons.AutoMirrored.Rounded.Send
                            ),
                            ExportPresetCardSpec(
                                ExportPresetId.CUSTOM,
                                R.string.export_preset_custom,
                                R.string.export_preset_custom_desc,
                                Icons.Rounded.Tune
                            )
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            presets.forEach { preset ->
                                val selected = exportConfig.presetId == preset.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) StudioColors.ElevatedSurface else StudioColors.ObsidianDeep
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSelectPreset(preset.id) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) StudioColors.ElectricCyanContainer else StudioColors.CardSurface
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = preset.icon,
                                            contentDescription = null,
                                            tint = if (selected) StudioColors.ElectricCyan else StudioColors.TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = stringResource(preset.titleRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) StudioColors.ElectricCyan else StudioColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(preset.descRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (exportConfig.presetId == ExportPresetId.CUSTOM) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StudioColors.ObsidianDeep)
                                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.export_resolution),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioColors.TextPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TargetResolution.entries.forEach { res ->
                                        val sel = exportConfig.resolution == res
                                        FilterChip(
                                            selected = sel,
                                            onClick = { onUpdateCustom(res, null, null) },
                                            label = {
                                                LtrText(
                                                    text = res.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (sel) StudioColors.ElectricCyan else StudioColors.TextSecondary
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = StudioColors.ElectricCyanContainer,
                                                selectedLabelColor = StudioColors.ElectricCyan,
                                                containerColor = StudioColors.CardSurface,
                                                labelColor = StudioColors.TextSecondary
                                            )
                                        )
                                    }
                                }

                                HorizontalDivider(color = StudioColors.BorderSubtle)

                                Text(
                                    text = stringResource(R.string.export_codec),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioColors.TextPrimary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VideoCodec.entries.forEach { codec ->
                                        val sel = exportConfig.codec == codec
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (sel) StudioColors.ElectricCyanContainer else StudioColors.CardSurface
                                                )
                                                .border(
                                                    1.dp,
                                                    if (sel) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { onUpdateCustom(null, null, codec) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LtrText(
                                                text = codec.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (sel) StudioColors.ElectricCyan else StudioColors.TextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = StudioColors.BorderSubtle)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_fps_native),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioColors.TextSecondary
                                    )
                                    StudioBadge(
                                        text = "$displayFps FPS",
                                        accent = StudioColors.TextPrimary,
                                        isLtr = true
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_bitrate, exportConfig.videoBitrateMbps)
                                            .substringBefore("(").trim(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StudioColors.TextPrimary
                                    )
                                    LtrText(
                                        text = String.format(Locale.US, "%.1f Mbps", exportConfig.videoBitrateMbps),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioColors.ElectricCyan
                                    )
                                }
                                Slider(
                                    value = exportConfig.videoBitrateMbps,
                                    onValueChange = { onUpdateCustom(null, it, null) },
                                    valueRange = 1.5f..40f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = StudioColors.ElectricCyan,
                                        activeTrackColor = StudioColors.ElectricCyan,
                                        inactiveTrackColor = StudioColors.BorderSubtle
                                    )
                                )
                            }
                        }
                    }

                    // BiDi-Safe Output Summary Strip (strictly LTR-isolated with tabular numerals)
                    val resolvedDims = exportConfig.resolveTargetDimensions(sourceWidth, sourceHeight, aspectRatio)
                    val outW = resolvedDims?.first ?: sourceWidth
                    val outH = resolvedDims?.second ?: sourceHeight
                    val estimatedBytes = if (isAudioOnly) {
                        ((exportConfig.audioBitrateKbps * 1000.0 / 8.0) * (effectiveDurationMs / 1000.0)).toLong()
                    } else {
                        exportConfig.estimateOutputSizeBytes(effectiveDurationMs)
                    }
                    val estSizeLabel = if (estimatedBytes > 0L) "~${ExportConfig.formatBytes(estimatedBytes)}" else "—"
                    val codecShort = if (exportConfig.codec == VideoCodec.HEVC) "H.265" else "H.264"
                    val summaryLine = if (isAudioOnly) {
                        "AAC M4A • $estSizeLabel • ${exportConfig.audioBitrateKbps} kbps"
                    } else {
                        "${outW}×${outH} • $estSizeLabel • $displayFps FPS • $codecShort"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.export_summary_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextSecondary
                            )
                            if (!isAudioOnly) {
                                LtrText(
                                    text = aspectRatio.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.ElectricCyan
                                )
                            }
                        }
                        LtrText(
                            text = summaryLine,
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioColors.TextPrimary
                        )
                    }

                    // Primary Full-Width Electric Cyan CTA (52dp)
                    Button(
                        onClick = onStartExport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.ElectricCyan,
                            contentColor = StudioColors.OnElectricCyan
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isAudioOnly) R.string.export_start_audio else R.string.export_start_short
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }

                    // Secondary Sleek Row: Preview + Add to Queue (48dp each)
                    if (!isAudioOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPreviewExport,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = StudioColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.export_preview_short),
                                    color = StudioColors.TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onQueueExport,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QueuePlayNext,
                                    contentDescription = null,
                                    tint = StudioColors.ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.export_queue_short),
                                    color = StudioColors.ElectricCyan,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
