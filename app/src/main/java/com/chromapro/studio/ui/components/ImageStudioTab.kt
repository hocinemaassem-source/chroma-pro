package com.chromapro.studio.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.ImageCompressionMode
import com.chromapro.studio.model.ImageMaxResolution
import com.chromapro.studio.model.ImageOptimizeConfig
import com.chromapro.studio.model.ImageOutputFormat
import com.chromapro.studio.model.ImageStudioUiState
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.ExportHistoryEntry
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageStudioTab(
    state: ImageStudioUiState,
    customImagePresets: List<CustomUserPreset>,
    recentHistory: List<ExportHistoryEntry>,
    onPickImages: () -> Unit,
    onSelectActiveIndex: (Int) -> Unit,
    onUpdateConfig: ((ImageOptimizeConfig) -> ImageOptimizeConfig) -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onRunAiPhotoAutoTune: () -> Unit,
    onResetEnhancements: () -> Unit,
    onSaveCustomImagePreset: (String) -> Unit,
    onApplyCustomPreset: (CustomUserPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onStartOptimizeQueue: () -> Unit,
    onShareUris: (List<Uri>) -> Unit,
    onOpenRecentMedia: (Uri, String) -> Unit,
    onViewAllHistory: () -> Unit
) {
    var showSavePresetDialog by remember { mutableStateOf(false) }

    if (state.selectedImages.isEmpty()) {
        PhotosHomeHub(
            isInspecting = state.isInspectingImages,
            selectedFormat = state.config.format,
            heifSupported = state.heifSupported,
            recentHistory = recentHistory,
            onSelectQuickFormat = { fmt -> onUpdateConfig { it.copy(format = fmt) } },
            onPickImages = onPickImages,
            onOpenRecentMedia = onOpenRecentMedia,
            onViewAllHistory = onViewAllHistory
        )
        return
    }

    val cfg = state.config
    val enh = cfg.enhance

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.selectedImages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.selectedImages.forEachIndexed { idx, item ->
                    FilterChip(
                        selected = idx == state.activeIndex,
                        onClick = { onSelectActiveIndex(idx) },
                        label = {
                            Text(
                                text = "${idx + 1}. ${item.displayName.take(14)}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
        }

        // Interactive Zoomable Before/After Split Comparator
        ZoomableImageCompareViewport(
            preview = state.preview,
            splitPosition = state.splitPosition,
            isBuildingPreview = state.isBuildingPreview,
            onSplitPositionChange = onSplitPositionChange
        )

        // Compression Controls Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.CardSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.img_format_title),
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImageOutputFormat.entries.forEach { fmt ->
                    val label = if (fmt == ImageOutputFormat.HEIF && !state.heifSupported) {
                        "${fmt.label}*"
                    } else {
                        fmt.label
                    }
                    FilterChip(
                        selected = cfg.format == fmt,
                        onClick = { onUpdateConfig { it.copy(format = fmt) } },
                        label = { LtrText(text = label, style = MaterialTheme.typography.labelMedium, color = if (cfg.format == fmt) StudioColors.ElectricCyan else StudioColors.TextSecondary) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.ElectricCyanContainer,
                            selectedLabelColor = StudioColors.ElectricCyan,
                            containerColor = StudioColors.ObsidianDeep,
                            labelColor = StudioColors.TextSecondary
                        )
                    )
                }
            }

            if (cfg.format.supportsQuality) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = cfg.compressionMode == ImageCompressionMode.QUALITY_SLIDER,
                        onClick = { onUpdateConfig { it.copy(compressionMode = ImageCompressionMode.QUALITY_SLIDER) } },
                        label = { Text(stringResource(R.string.img_mode_quality), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.ElectricCyanContainer,
                            selectedLabelColor = StudioColors.ElectricCyan,
                            containerColor = StudioColors.ObsidianDeep,
                            labelColor = StudioColors.TextSecondary
                        )
                    )
                    FilterChip(
                        selected = cfg.compressionMode == ImageCompressionMode.TARGET_SIZE_KB,
                        onClick = { onUpdateConfig { it.copy(compressionMode = ImageCompressionMode.TARGET_SIZE_KB) } },
                        label = { Text(stringResource(R.string.img_mode_target_size), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.ElectricCyanContainer,
                            selectedLabelColor = StudioColors.ElectricCyan,
                            containerColor = StudioColors.ObsidianDeep,
                            labelColor = StudioColors.TextSecondary
                        )
                    )
                }

                if (cfg.compressionMode == ImageCompressionMode.QUALITY_SLIDER) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.img_mode_quality),
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioColors.TextPrimary
                        )
                        LtrText(
                            text = "${cfg.qualityPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioColors.ElectricCyan
                        )
                    }
                    Slider(
                        value = cfg.qualityPercent.toFloat(),
                        onValueChange = { v -> onUpdateConfig { it.copy(qualityPercent = v.roundToInt().coerceIn(50, 100)) } },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = StudioColors.ElectricCyan,
                            activeTrackColor = StudioColors.ElectricCyan,
                            inactiveTrackColor = StudioColors.BorderSubtle
                        )
                    )
                } else {
                    var customKbText by remember(cfg.targetMaxSizeKb) {
                        mutableStateOf(cfg.targetMaxSizeKb.toString())
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(200, 500, 1024, 2048).forEach { kb ->
                            val lbl = if (kb >= 1024) "${kb / 1024} MB" else "$kb KB"
                            val sel = cfg.targetMaxSizeKb == kb
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    customKbText = kb.toString()
                                    onUpdateConfig { it.copy(targetMaxSizeKb = kb) }
                                },
                                label = {
                                    LtrText(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) StudioColors.ElectricCyan else StudioColors.TextSecondary
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.ElectricCyanContainer,
                                    selectedLabelColor = StudioColors.ElectricCyan,
                                    containerColor = StudioColors.ObsidianDeep,
                                    labelColor = StudioColors.TextSecondary
                                )
                            )
                        }
                    }
                    LtrBox(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = customKbText,
                            onValueChange = { txt ->
                                customKbText = txt.filter { it.isDigit() }.take(5)
                                val parsed = customKbText.toIntOrNull()
                                if (parsed != null && parsed in 30..20000) {
                                    onUpdateConfig { it.copy(targetMaxSizeKb = parsed) }
                                }
                            },
                            label = { Text(stringResource(R.string.img_target_kb_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            HorizontalDivider(color = StudioColors.BorderSubtle)

            Text(
                text = stringResource(R.string.img_resolution_title),
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImageMaxResolution.entries.forEach { res ->
                    val sel = cfg.maxResolution == res
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateConfig { it.copy(maxResolution = res) } },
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
                            containerColor = StudioColors.ObsidianDeep,
                            labelColor = StudioColors.TextSecondary
                        )
                    )
                }
            }

            if (cfg.maxResolution == ImageMaxResolution.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.img_resolution_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextSecondary
                    )
                    LtrText(
                        text = "${cfg.customMaxEdgePx} px",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.ElectricCyan
                    )
                }
                Slider(
                    value = cfg.customMaxEdgePx.toFloat(),
                    onValueChange = { v -> onUpdateConfig { it.copy(customMaxEdgePx = v.roundToInt().coerceIn(480, 4096)) } },
                    valueRange = 480f..4096f,
                    colors = SliderDefaults.colors(
                        thumbColor = StudioColors.ElectricCyan,
                        activeTrackColor = StudioColors.ElectricCyan,
                        inactiveTrackColor = StudioColors.BorderSubtle
                    )
                )
            }

            // EXIF Strip Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.ObsidianDeep)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.img_strip_exif),
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.img_strip_exif_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = cfg.stripMetadata,
                    onCheckedChange = { strip -> onUpdateConfig { it.copy(stripMetadata = strip) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioColors.OnElectricCyan,
                        checkedTrackColor = StudioColors.ElectricCyan,
                        uncheckedThumbColor = StudioColors.TextSecondary,
                        uncheckedTrackColor = StudioColors.ElevatedSurface
                    )
                )
            }
        }

        // Quality-Preserving Enhancement Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.CardSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.img_enhance_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                TextButton(
                    onClick = onResetEnhancements,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = StudioColors.ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = StudioColors.ElectricCyan
                    )
                }
            }

            // Optional AI Photo Auto-Tune
            Button(
                onClick = onRunAiPhotoAutoTune,
                enabled = !state.isAiTuningPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.ElectricCyanContainer,
                    contentColor = StudioColors.ElectricCyan
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (state.isAiTuningPhoto) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = StudioColors.ElectricCyan
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.img_ai_autotune), style = MaterialTheme.typography.labelLarge)
            }

            if (enh.reasoning.isNotBlank()) {
                Text(
                    text = enh.reasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextPrimary
                )
            }
            if (!state.photoAiFallbackReason.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.fallback_notice, state.photoAiFallbackReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.WarningAmber
                )
            }

            ImageSliderRow(
                label = stringResource(R.string.img_clarity, (enh.clarity * 100f).roundToInt()),
                valueText = "${(enh.clarity * 100f).roundToInt()}%",
                value = enh.clarity,
                range = 0f..1f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(clarity = v)) } }
            )
            ImageSliderRow(
                label = stringResource(R.string.img_denoise, (enh.denoise * 100f).roundToInt()),
                valueText = "${(enh.denoise * 100f).roundToInt()}%",
                value = enh.denoise,
                range = 0f..1f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(denoise = v)) } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.img_auto_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioColors.TextPrimary
                )
                Switch(
                    checked = enh.autoBalance,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(enhance = it.enhance.copy(autoBalance = on)) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioColors.OnElectricCyan,
                        checkedTrackColor = StudioColors.ElectricCyan,
                        uncheckedThumbColor = StudioColors.TextSecondary,
                        uncheckedTrackColor = StudioColors.ElevatedSurface
                    )
                )
            }

            if (enh.autoBalance) {
                ImageSliderRow(
                    label = stringResource(R.string.img_auto_balance_intensity, (enh.autoBalanceIntensity * 100f).roundToInt()),
                    valueText = "${(enh.autoBalanceIntensity * 100f).roundToInt()}%",
                    value = enh.autoBalanceIntensity,
                    range = 0f..1f,
                    onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(autoBalanceIntensity = v)) } }
                )
            }

            ImageSliderRow(
                label = stringResource(R.string.param_exposure),
                valueText = String.format(Locale.US, "%+.2f EV", enh.exposure),
                value = enh.exposure,
                range = -1.5f..1.5f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(exposure = v)) } }
            )
            ImageSliderRow(
                label = stringResource(R.string.param_contrast),
                valueText = String.format(Locale.US, "%.2fx", enh.contrast),
                value = enh.contrast,
                range = 0.6f..1.5f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(contrast = v)) } }
            )
            ImageSliderRow(
                label = stringResource(R.string.param_saturation),
                valueText = String.format(Locale.US, "%.2fx", enh.saturation),
                value = enh.saturation,
                range = 0.0f..1.8f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(saturation = v)) } }
            )
            ImageSliderRow(
                label = stringResource(R.string.param_warmth),
                valueText = String.format(Locale.US, "%+.2f", enh.warmth),
                value = enh.warmth,
                range = -1.0f..1.0f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(warmth = v)) } }
            )

            HorizontalDivider(color = StudioColors.BorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.custom_presets_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                OutlinedButton(
                    onClick = { showSavePresetDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_save_preset))
                }
            }
            if (customImagePresets.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    customImagePresets.forEach { preset ->
                        InputChip(
                            selected = false,
                            onClick = { onApplyCustomPreset(preset) },
                            label = { Text(preset.name, maxLines = 1) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeleteCustomPreset(preset.id) },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_delete), modifier = Modifier.size(14.dp))
                                }
                            },
                            colors = InputChipDefaults.inputChipColors(
                                containerColor = StudioColors.ElevatedSurface,
                                labelColor = StudioColors.TextPrimary
                            )
                        )
                    }
                }
            }
        }

        // Primary Save / Batch Optimize CTA + Share All
        Button(
            onClick = onStartOptimizeQueue,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.ElectricCyan,
                contentColor = StudioColors.OnElectricCyan
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Compress, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.selectedImages.size > 1) {
                    stringResource(R.string.img_save_batch, state.selectedImages.size)
                } else {
                    stringResource(R.string.img_save_single)
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.lastSavedBatchUris.isNotEmpty()) {
            OutlinedButton(
                onClick = { onShareUris(state.lastSavedBatchUris) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.lastSavedBatchUris.size > 1) {
                        stringResource(R.string.action_share_all)
                    } else {
                        stringResource(R.string.action_share)
                    }
                )
            }
        }
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = StudioColors.CardSurface,
            title = { Text(stringResource(R.string.save_preset_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.save_preset_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetName.isNotBlank()) {
                            onSaveCustomImagePreset(presetName)
                            showSavePresetDialog = false
                        }
                    },
                    enabled = presetName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.ElectricCyan,
                        contentColor = StudioColors.OnElectricCyan
                    )
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = StudioColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ImageSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LtrText(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.ElectricCyan
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.ElectricCyan,
                activeTrackColor = StudioColors.ElectricCyan,
                inactiveTrackColor = StudioColors.BorderSubtle
            )
        )
    }
}

/**
 * Clean Photos Home Hub:
 * - Balanced hero import card with 52dp Electric Cyan CTA
 * - Equal-width 4-chip Quick Format selector (WebP, HEIF, JPEG, PNG) with zero overflow at 360dp
 * - Compact Quick Recent preview strip (when history exists)
 * - Sleek single-line privacy shield badge
 */
@Composable
private fun PhotosHomeHub(
    isInspecting: Boolean,
    selectedFormat: ImageOutputFormat,
    heifSupported: Boolean,
    recentHistory: List<ExportHistoryEntry>,
    onSelectQuickFormat: (ImageOutputFormat) -> Unit,
    onPickImages: () -> Unit,
    onOpenRecentMedia: (Uri, String) -> Unit,
    onViewAllHistory: () -> Unit
) {
    val quickFormats = listOf(
        ImageOutputFormat.WEBP_LOSSY to "WebP",
        ImageOutputFormat.HEIF to if (heifSupported) "HEIF" else "HEIF*",
        ImageOutputFormat.JPEG to "JPEG",
        ImageOutputFormat.PNG to "PNG"
    )
    val recentPhotos = remember(recentHistory) {
        val photos = recentHistory.filter { it.mediaType == ExportMediaType.IMAGE }
        photos.ifEmpty { recentHistory }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioEmptyStateCard(
            icon = Icons.Rounded.PhotoLibrary,
            title = stringResource(R.string.img_empty_title),
            description = stringResource(R.string.img_empty_desc),
            primaryActionLabel = stringResource(R.string.img_pick_photos),
            primaryActionIcon = Icons.Rounded.PhotoLibrary,
            isLoading = isInspecting,
            onPrimaryAction = onPickImages
        )

        // Quick Format Selector Bar (equal-width 4 pills — zero overflow at 360dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.CardSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.img_quick_format_title),
                style = MaterialTheme.typography.labelLarge,
                color = StudioColors.TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickFormats.forEach { (fmt, shortLabel) ->
                    val isSelected = selectedFormat == fmt ||
                        (fmt == ImageOutputFormat.WEBP_LOSSY && selectedFormat == ImageOutputFormat.WEBP_LOSSLESS)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) StudioColors.ElectricCyanContainer else StudioColors.ObsidianDeep
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectQuickFormat(fmt) },
                        contentAlignment = Alignment.Center
                    ) {
                        LtrText(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) StudioColors.ElectricCyan else StudioColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        QuickRecentExportsStrip(
            entries = recentPhotos,
            onOpenEntry = onOpenRecentMedia,
            onViewAll = onViewAllHistory
        )

        StudioPrivacyBadge()
    }
}
