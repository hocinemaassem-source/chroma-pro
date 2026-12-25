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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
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
import com.chromapro.studio.security.PresetKind
import com.chromapro.studio.ui.theme.ChromaColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageStudioTab(
    state: ImageStudioUiState,
    customImagePresets: List<CustomUserPreset>,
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
    onShareUris: (List<Uri>) -> Unit
) {
    var showSavePresetDialog by remember { mutableStateOf(false) }

    if (state.selectedImages.isEmpty()) {
        EmptyImageStudioWelcome(
            isInspecting = state.isInspectingImages,
            onPickImages = onPickImages
        )
        return
    }

    val cfg = state.config
    val enh = cfg.enhance

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Batch selector bar + Change Photos
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (state.selectedImages.size > 1) {
                    stringResource(R.string.img_batch_count, state.selectedImages.size)
                } else {
                    state.activeImage?.displayName.orEmpty()
                },
                style = MaterialTheme.typography.labelLarge,
                color = ChromaColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onPickImages) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.img_add_more))
            }
        }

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
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChromaColors.CyanMuted,
                            selectedLabelColor = ChromaColors.CyanAccent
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
                .background(ChromaColors.SurfaceCard)
                .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.img_format_title),
                style = MaterialTheme.typography.labelLarge,
                color = ChromaColors.CyanAccent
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
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChromaColors.CyanMuted,
                            selectedLabelColor = ChromaColors.CyanAccent
                        )
                    )
                }
            }

            if (cfg.format.supportsQuality) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cfg.compressionMode == ImageCompressionMode.QUALITY_SLIDER,
                        onClick = { onUpdateConfig { it.copy(compressionMode = ImageCompressionMode.QUALITY_SLIDER) } },
                        label = { Text(stringResource(R.string.img_mode_quality)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChromaColors.CyanMuted,
                            selectedLabelColor = ChromaColors.CyanAccent
                        )
                    )
                    FilterChip(
                        selected = cfg.compressionMode == ImageCompressionMode.TARGET_SIZE_KB,
                        onClick = { onUpdateConfig { it.copy(compressionMode = ImageCompressionMode.TARGET_SIZE_KB) } },
                        label = { Text(stringResource(R.string.img_mode_target_size)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChromaColors.CyanMuted,
                            selectedLabelColor = ChromaColors.CyanAccent
                        )
                    )
                }

                if (cfg.compressionMode == ImageCompressionMode.QUALITY_SLIDER) {
                    Text(
                        text = stringResource(R.string.img_quality_label, cfg.qualityPercent),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = cfg.qualityPercent.toFloat(),
                        onValueChange = { v -> onUpdateConfig { it.copy(qualityPercent = v.roundToInt().coerceIn(50, 100)) } },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = ChromaColors.CyanAccent,
                            activeTrackColor = ChromaColors.CyanAccent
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
                            FilterChip(
                                selected = cfg.targetMaxSizeKb == kb,
                                onClick = {
                                    customKbText = kb.toString()
                                    onUpdateConfig { it.copy(targetMaxSizeKb = kb) }
                                },
                                label = { Text(lbl) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChromaColors.CyanMuted,
                                    selectedLabelColor = ChromaColors.CyanAccent
                                )
                            )
                        }
                    }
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

            HorizontalDivider(color = ChromaColors.BorderSubtle)

            Text(
                text = stringResource(R.string.img_resolution_title),
                style = MaterialTheme.typography.labelLarge,
                color = ChromaColors.CyanAccent
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImageMaxResolution.entries.forEach { res ->
                    FilterChip(
                        selected = cfg.maxResolution == res,
                        onClick = { onUpdateConfig { it.copy(maxResolution = res) } },
                        label = { Text(res.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChromaColors.CyanMuted,
                            selectedLabelColor = ChromaColors.CyanAccent
                        )
                    )
                }
            }

            if (cfg.maxResolution == ImageMaxResolution.CUSTOM) {
                Text(
                    text = stringResource(R.string.img_custom_edge_label, cfg.customMaxEdgePx),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChromaColors.TextSecondary
                )
                Slider(
                    value = cfg.customMaxEdgePx.toFloat(),
                    onValueChange = { v -> onUpdateConfig { it.copy(customMaxEdgePx = v.roundToInt().coerceIn(480, 4096)) } },
                    valueRange = 480f..4096f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChromaColors.CyanAccent,
                        activeTrackColor = ChromaColors.CyanAccent
                    )
                )
            }

            // EXIF Strip Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ChromaColors.SurfaceDark)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.img_strip_exif),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = stringResource(R.string.img_strip_exif_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = ChromaColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = cfg.stripMetadata,
                    onCheckedChange = { strip -> onUpdateConfig { it.copy(stripMetadata = strip) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ChromaColors.Obsidian,
                        checkedTrackColor = ChromaColors.CyanAccent
                    )
                )
            }
        }

        // Quality-Preserving Enhancement Card ("بنفس الجودة أو أحسن")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ChromaColors.SurfaceCard)
                .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(16.dp))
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
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.AmberAccent
                )
                TextButton(onClick = onResetEnhancements) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_reset))
                }
            }

            // Optional AI Photo Auto-Tune (Header Auth + Offline Fallback)
            Button(
                onClick = onRunAiPhotoAutoTune,
                enabled = !state.isAiTuningPhoto,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChromaColors.CyanMuted,
                    contentColor = ChromaColors.CyanAccent
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (state.isAiTuningPhoto) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ChromaColors.CyanAccent
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.img_ai_autotune))
            }

            if (enh.reasoning.isNotBlank()) {
                Text(
                    text = enh.reasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChromaColors.TextPrimary
                )
            }
            if (!state.photoAiFallbackReason.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.fallback_notice, state.photoAiFallbackReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChromaColors.AmberAccent
                )
            }

            ImageSliderRow(
                label = stringResource(R.string.img_clarity, (enh.clarity * 100f).roundToInt()),
                value = enh.clarity,
                range = 0f..1f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(clarity = v)) } }
            )
            ImageSliderRow(
                label = stringResource(R.string.img_denoise, (enh.denoise * 100f).roundToInt()),
                value = enh.denoise,
                range = 0f..1f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(denoise = v)) } }
            )

            // Auto Exposure & Contrast Balance Toggle + Intensity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.img_auto_balance),
                    style = MaterialTheme.typography.labelLarge
                )
                Switch(
                    checked = enh.autoBalance,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(enhance = it.enhance.copy(autoBalance = on)) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ChromaColors.Obsidian,
                        checkedTrackColor = ChromaColors.CyanAccent
                    )
                )
            }

            if (enh.autoBalance) {
                ImageSliderRow(
                    label = stringResource(R.string.img_auto_balance_intensity, (enh.autoBalanceIntensity * 100f).roundToInt()),
                    value = enh.autoBalanceIntensity,
                    range = 0f..1f,
                    onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(autoBalanceIntensity = v)) } }
                )
            }

            // Manual / AI fine-tune sliders
            ImageSliderRow(
                label = "${stringResource(R.string.param_exposure)} (${String.format(Locale.US, "%+.2f", enh.exposure)})",
                value = enh.exposure,
                range = -1.5f..1.5f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(exposure = v)) } }
            )
            ImageSliderRow(
                label = "${stringResource(R.string.param_contrast)} (${String.format(Locale.US, "%.2fx", enh.contrast)})",
                value = enh.contrast,
                range = 0.6f..1.5f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(contrast = v)) } }
            )
            ImageSliderRow(
                label = "${stringResource(R.string.param_saturation)} (${String.format(Locale.US, "%.2fx", enh.saturation)})",
                value = enh.saturation,
                range = 0.0f..1.8f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(saturation = v)) } }
            )
            ImageSliderRow(
                label = "${stringResource(R.string.param_warmth)} (${String.format(Locale.US, "%+.2f", enh.warmth)})",
                value = enh.warmth,
                range = -1.0f..1.0f,
                onChange = { v -> onUpdateConfig { it.copy(enhance = it.enhance.copy(warmth = v)) } }
            )

            HorizontalDivider(color = ChromaColors.BorderSubtle)

            // Custom Saved Image Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.custom_presets_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.AmberAccent
                )
                OutlinedButton(onClick = { showSavePresetDialog = true }) {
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
                            label = { Text(preset.name) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeleteCustomPreset(preset.id) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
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
                containerColor = ChromaColors.CyanAccent,
                contentColor = ChromaColors.Obsidian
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
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (state.lastSavedBatchUris.isNotEmpty()) {
            OutlinedButton(
                onClick = { onShareUris(state.lastSavedBatchUris) },
                modifier = Modifier.fillMaxWidth(),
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
            containerColor = ChromaColors.SurfaceDark,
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
                        containerColor = ChromaColors.CyanAccent,
                        contentColor = ChromaColors.Obsidian
                    )
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ImageSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ChromaColors.TextPrimary
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ChromaColors.CyanAccent,
                activeTrackColor = ChromaColors.CyanAccent,
                inactiveTrackColor = ChromaColors.BorderSubtle
            )
        )
    }
}

@Composable
private fun EmptyImageStudioWelcome(
    isInspecting: Boolean,
    onPickImages: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp)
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
                .background(ChromaColors.AmberMuted.copy(alpha = 0.55f))
                .border(1.5.dp, ChromaColors.AmberAccent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = ChromaColors.AmberAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Text(
            text = stringResource(R.string.img_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = ChromaColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = stringResource(R.string.img_empty_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = ChromaColors.TextSecondary,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onPickImages,
            enabled = !isInspecting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ChromaColors.CyanAccent,
                contentColor = ChromaColors.Obsidian
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isInspecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = ChromaColors.Obsidian
                )
            } else {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.img_pick_photos),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
