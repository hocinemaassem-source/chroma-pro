package com.chromapro.studio.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chromapro.studio.R
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.LiveLumaReading
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.PresetKind
import com.chromapro.studio.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Organized 4-Tab Pro Dock (equal-width tabs with zero horizontal clipping at 360dp):
 * 1. AI Brain (الذكاء AI) — AI Auto-Grade, Offline Auto, Reasoning, Skin Tone Protection (no histogram clutter)
 * 2. Color & Tone (الألوان) — Compact EV/Luma meter + neatly spaced manual sliders with LTR tabular chips
 * 3. LUTs & Presets (الأنماط LUT) — Visual swatch preview cards with Electric Cyan active ring + Custom Presets
 * 4. Trim & Audio (القص والصوت) — Media3 Clipping RangeSlider, Aspect/Crop framing, and Audio controls
 */
@Composable
fun GradingControlsPanel(
    state: StudioUiState,
    liveLumaReading: LiveLumaReading?,
    onSelectTab: (StudioTab) -> Unit,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onSelectLut: (CinematicLutPreset) -> Unit,
    onLutIntensityChange: (Float) -> Unit,
    onUpdateTrimRange: (Long, Long) -> Unit,
    onApplyTrimFinished: () -> Unit,
    onSelectAudioMode: (VideoAudioMode) -> Unit,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onApplyCustomPreset: (CustomUserPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(18.dp))
    ) {
        // Equal-width 4-Tab Pro Dock Header (zero clipped labels at 360dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioColors.ObsidianDeep.copy(alpha = 0.45f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProDockTabItem(
                selected = state.activeTab == StudioTab.AI_BRAIN,
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.tab_ai),
                onClick = { onSelectTab(StudioTab.AI_BRAIN) },
                modifier = Modifier.weight(1f)
            )
            ProDockTabItem(
                selected = state.activeTab == StudioTab.COLOR_TONE,
                icon = Icons.Rounded.Tune,
                label = stringResource(R.string.tab_color),
                onClick = { onSelectTab(StudioTab.COLOR_TONE) },
                modifier = Modifier.weight(1f)
            )
            ProDockTabItem(
                selected = state.activeTab == StudioTab.LUTS_PRESETS,
                icon = Icons.Rounded.ColorLens,
                label = stringResource(R.string.tab_luts),
                onClick = { onSelectTab(StudioTab.LUTS_PRESETS) },
                modifier = Modifier.weight(1f)
            )
            ProDockTabItem(
                selected = state.activeTab == StudioTab.TRIM_AUDIO,
                icon = Icons.Rounded.ContentCut,
                label = stringResource(R.string.tab_trim_audio),
                onClick = { onSelectTab(StudioTab.TRIM_AUDIO) },
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderSubtle)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.activeTab) {
                StudioTab.AI_BRAIN -> AiBrainTabContent(
                    state = state,
                    onRunAiGrade = onRunAiGrade,
                    onRunOfflineGrade = onRunOfflineGrade,
                    onUpdateParams = onUpdateParams,
                    onReset = onReset
                )

                StudioTab.COLOR_TONE -> ColorToneTabContent(
                    params = state.gradingParams,
                    liveLumaReading = liveLumaReading,
                    onUpdateParams = onUpdateParams,
                    onReset = onReset
                )

                StudioTab.LUTS_PRESETS -> LutsAndPresetsTabContent(
                    state = state,
                    onSelectLut = onSelectLut,
                    onLutIntensityChange = onLutIntensityChange,
                    onSaveCustomPreset = onSaveCustomPreset,
                    onApplyCustomPreset = onApplyCustomPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset
                )

                StudioTab.TRIM_AUDIO -> TrimCropAndAudioTabContent(
                    state = state,
                    onUpdateTrimRange = onUpdateTrimRange,
                    onApplyTrimFinished = onApplyTrimFinished,
                    onSelectAspectRatio = onSelectAspectRatio,
                    onSelectAudioMode = onSelectAudioMode
                )
            }
        }
    }
}

@Composable
private fun ProDockTabItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) StudioColors.ElectricCyan else StudioColors.TextSecondary
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .background(if (selected) StudioColors.CardSurface else Color.Transparent)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) StudioColors.ElectricCyan else Color.Transparent)
        )
    }
}

@Composable
private fun AiBrainTabContent(
    state: StudioUiState,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onReset: () -> Unit
) {
    val analysisReady = state.analysisResult != null && !state.isAnalyzingVideo

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onRunAiGrade,
            enabled = analysisReady && !state.isGrading,
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.ElectricCyan,
                contentColor = StudioColors.OnElectricCyan
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            if (state.isGrading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = StudioColors.OnElectricCyan
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_ai_grade),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onRunOfflineGrade,
            enabled = analysisReady && !state.isGrading,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = null,
                tint = StudioColors.TextPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_offline_grade),
                color = StudioColors.TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (state.isGrading) {
        StudioLoadingCard(
            message = stringResource(
                if (state.hasApiKey) R.string.grading_gemini else R.string.grading_offline
            )
        )
    }

    if (state.gradingSource != GradingSource.NONE || state.gradingParams.reasoning.isNotBlank()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.ElevatedSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (sourceLabel, accent) = when (state.gradingSource) {
                    GradingSource.GEMINI_AI -> "${stringResource(R.string.source_gemini)} (${state.geminiModelId})" to StudioColors.ElectricCyan
                    GradingSource.OFFLINE_HISTOGRAM -> stringResource(R.string.source_offline) to StudioColors.WarningAmber
                    GradingSource.MANUAL -> stringResource(R.string.source_manual) to StudioColors.SuccessGreen
                    GradingSource.NONE -> "" to StudioColors.TextSecondary
                }
                if (sourceLabel.isNotEmpty()) {
                    StudioBadge(
                        text = sourceLabel,
                        accent = accent,
                        isLtr = state.gradingSource == GradingSource.GEMINI_AI
                    )
                }
                TextButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = StudioColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = StudioColors.TextSecondary
                    )
                }
            }

            if (state.gradingParams.reasoning.isNotBlank()) {
                Text(
                    text = state.gradingParams.reasoning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.TextPrimary
                )
            }

            if (!state.fallbackReason.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.fallback_notice, state.fallbackReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.WarningAmber
                )
            }
        }
    }

    SkinToneProtectCard(
        checked = state.gradingParams.skinToneProtect,
        onCheckedChange = { enabled ->
            onUpdateParams { it.copy(skinToneProtect = enabled) }
        }
    )
}

@Composable
private fun ColorToneTabContent(
    params: ColorGradingParams,
    liveLumaReading: LiveLumaReading?,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onReset: () -> Unit
) {
    if (liveLumaReading != null) {
        LiveLumaExposureMeter(reading = liveLumaReading)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(
            onClick = onReset,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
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

    GradingSliderRow(
        label = stringResource(R.string.param_exposure),
        value = params.exposure,
        valueRange = ColorGradingParams.EXPOSURE_MIN..ColorGradingParams.EXPOSURE_MAX,
        valueText = String.format(Locale.US, "%+.2f EV", params.exposure),
        onValueChange = { v -> onUpdateParams { it.copy(exposure = v) } },
        onResetSingle = { onUpdateParams { it.copy(exposure = 0.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_contrast),
        value = params.contrast,
        valueRange = ColorGradingParams.CONTRAST_MIN..ColorGradingParams.CONTRAST_MAX,
        valueText = String.format(Locale.US, "%.2fx", params.contrast),
        onValueChange = { v -> onUpdateParams { it.copy(contrast = v) } },
        onResetSingle = { onUpdateParams { it.copy(contrast = 1.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_highlights),
        value = params.highlights,
        valueRange = ColorGradingParams.HIGHLIGHTS_MIN..ColorGradingParams.HIGHLIGHTS_MAX,
        valueText = String.format(Locale.US, "%+.2f", params.highlights),
        onValueChange = { v -> onUpdateParams { it.copy(highlights = v) } },
        onResetSingle = { onUpdateParams { it.copy(highlights = 0.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_shadows),
        value = params.shadows,
        valueRange = ColorGradingParams.SHADOWS_MIN..ColorGradingParams.SHADOWS_MAX,
        valueText = String.format(Locale.US, "%+.2f", params.shadows),
        onValueChange = { v -> onUpdateParams { it.copy(shadows = v) } },
        onResetSingle = { onUpdateParams { it.copy(shadows = 0.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_warmth),
        value = params.warmth,
        valueRange = ColorGradingParams.WARMTH_MIN..ColorGradingParams.WARMTH_MAX,
        valueText = String.format(Locale.US, "%+.2f", params.warmth),
        onValueChange = { v -> onUpdateParams { it.copy(warmth = v) } },
        onResetSingle = { onUpdateParams { it.copy(warmth = 0.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_saturation),
        value = params.saturation,
        valueRange = ColorGradingParams.SATURATION_MIN..ColorGradingParams.SATURATION_MAX,
        valueText = String.format(Locale.US, "%.2fx", params.saturation),
        onValueChange = { v -> onUpdateParams { it.copy(saturation = v) } },
        onResetSingle = { onUpdateParams { it.copy(saturation = 1.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_vibrance),
        value = params.vibrance,
        valueRange = ColorGradingParams.VIBRANCE_MIN..ColorGradingParams.VIBRANCE_MAX,
        valueText = String.format(Locale.US, "%+.2f", params.vibrance),
        onValueChange = { v -> onUpdateParams { it.copy(vibrance = v) } },
        onResetSingle = { onUpdateParams { it.copy(vibrance = 0.0f) } }
    )
    GradingSliderRow(
        label = stringResource(R.string.param_sharpness),
        value = params.sharpness,
        valueRange = ColorGradingParams.SHARPNESS_MIN..ColorGradingParams.SHARPNESS_MAX,
        valueText = String.format(Locale.US, "%d%%", (params.sharpness * 100f).toInt()),
        onValueChange = { v -> onUpdateParams { it.copy(sharpness = v) } },
        onResetSingle = { onUpdateParams { it.copy(sharpness = 0.0f) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LutsAndPresetsTabContent(
    state: StudioUiState,
    onSelectLut: (CinematicLutPreset) -> Unit,
    onLutIntensityChange: (Float) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onApplyCustomPreset: (CustomUserPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    val videoPresets = remember(state.customPresets) {
        state.customPresets.filter { it.kind == PresetKind.VIDEO }
    }

    Text(
        text = stringResource(R.string.lut_section_title),
        style = MaterialTheme.typography.titleSmall,
        color = StudioColors.TextPrimary
    )

    val luts = listOf(
        Triple(CinematicLutPreset.NONE, R.string.lut_none, listOf(Color(0xFF1E293B), Color(0xFF475569))),
        Triple(CinematicLutPreset.CINEMA_TEAL_ORANGE, R.string.lut_cinema_teal, listOf(Color(0xFF0E7490), Color(0xFFF97316))),
        Triple(CinematicLutPreset.WARM_FILM, R.string.lut_warm_film, listOf(Color(0xFF78350F), Color(0xFFF59E0B))),
        Triple(CinematicLutPreset.CLEAN_VLOG, R.string.lut_clean_vlog, listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8))),
        Triple(CinematicLutPreset.MOODY_DARK, R.string.lut_moody_dark, listOf(Color(0xFF0F172A), Color(0xFF334155))),
        Triple(CinematicLutPreset.VIBRANT_HDR, R.string.lut_vibrant_hdr, listOf(Color(0xFF06B6D4), Color(0xFF22C55E))),
        Triple(CinematicLutPreset.BW_NOIR, R.string.lut_bw_noir, listOf(Color(0xFF111827), Color(0xFFD1D5DB)))
    )

    // Visual LUT Preview Cards with Electric Cyan active border ring
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        luts.forEach { (preset, labelRes, swatchColors) ->
            val selected = state.lutPreset == preset
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) StudioColors.ElevatedSurface else StudioColors.ObsidianDeep)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectLut(preset) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.horizontalGradient(swatchColors))
                )
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) StudioColors.ElectricCyan else StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (state.lutPreset != CinematicLutPreset.NONE) {
        GradingSliderRow(
            label = stringResource(R.string.lut_intensity, (state.lutIntensity * 100f).roundToInt()),
            value = state.lutIntensity,
            valueRange = 0f..1f,
            valueText = "${(state.lutIntensity * 100f).roundToInt()}%",
            onValueChange = onLutIntensityChange,
            onResetSingle = { onLutIntensityChange(0.75f) }
        )
    }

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
            onClick = { showSaveDialog = true },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.action_save_preset), maxLines = 1)
        }
    }

    if (videoPresets.isEmpty()) {
        Text(
            text = stringResource(R.string.custom_presets_empty),
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSecondary
        )
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            videoPresets.forEach { preset ->
                InputChip(
                    selected = false,
                    onClick = { onApplyCustomPreset(preset) },
                    label = { Text(preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton(
                            onClick = { onDeleteCustomPreset(preset.id) },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_delete),
                                modifier = Modifier.size(14.dp)
                            )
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

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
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
                            onSaveCustomPreset(presetName)
                            showSaveDialog = false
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
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = StudioColors.TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrimCropAndAudioTabContent(
    state: StudioUiState,
    onUpdateTrimRange: (Long, Long) -> Unit,
    onApplyTrimFinished: () -> Unit,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    onSelectAudioMode: (VideoAudioMode) -> Unit
) {
    val meta = state.analysisResult?.metadata
    val totalMs = meta?.durationMs ?: 0L
    val startMs = state.trimRange.startMs.coerceIn(0L, totalMs)
    val endMs = if (state.trimRange.endMs <= 0L) totalMs else state.trimRange.endMs.coerceIn(startMs, totalMs)

    // 1. Trim Section
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.trim_section_title),
            style = MaterialTheme.typography.titleSmall,
            color = StudioColors.TextPrimary
        )
        if (totalMs > 500L) {
            val clipDuration = (endMs - startMs).coerceAtLeast(0L)
            LtrText(
                text = "${formatMsShort(startMs)} → ${formatMsShort(endMs)} (${formatMsShort(clipDuration)})",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.ElectricCyan
            )
        }
    }

    if (totalMs > 500L) {
        RangeSlider(
            value = startMs.toFloat()..endMs.toFloat(),
            onValueChange = { range ->
                onUpdateTrimRange(range.start.toLong(), range.endInclusive.toLong())
            },
            onValueChangeFinished = onApplyTrimFinished,
            valueRange = 0f..totalMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.ElectricCyan,
                activeTrackColor = StudioColors.ElectricCyan,
                inactiveTrackColor = StudioColors.BorderSubtle
            )
        )
    }

    HorizontalDivider(color = StudioColors.BorderSubtle)

    // 2. Crop / Aspect Ratio Framing Section
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AspectRatio,
                contentDescription = null,
                tint = StudioColors.ElectricCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.framing_title),
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary
            )
        }
        if (meta != null) {
            val dims = state.exportConfig.resolveTargetDimensions(
                meta.displayWidth,
                meta.displayHeight,
                state.aspectRatio
            ) ?: (meta.displayWidth to meta.displayHeight)
            LtrText(
                text = "${dims.first}×${dims.second}",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextSecondary
            )
        }
    }

    val ratios = listOf(
        AspectRatioOption.ORIGINAL to R.string.ratio_original,
        AspectRatioOption.REELS_9_16 to R.string.ratio_reels,
        AspectRatioOption.YOUTUBE_16_9 to R.string.ratio_youtube,
        AspectRatioOption.SQUARE_1_1 to R.string.ratio_square,
        AspectRatioOption.PORTRAIT_4_5 to R.string.ratio_portrait
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ratios.forEach { (option, labelRes) ->
            FilterChip(
                selected = state.aspectRatio == option,
                onClick = { onSelectAspectRatio(option) },
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudioColors.ElectricCyanContainer,
                    selectedLabelColor = StudioColors.ElectricCyan,
                    containerColor = StudioColors.ObsidianDeep,
                    labelColor = StudioColors.TextSecondary
                )
            )
        }
    }

    HorizontalDivider(color = StudioColors.BorderSubtle)

    // 3. Audio Track Section
    Text(
        text = stringResource(R.string.audio_section_title),
        style = MaterialTheme.typography.titleSmall,
        color = StudioColors.TextPrimary
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val audioOptions = listOf(
            VideoAudioMode.KEEP_AUDIO to R.string.audio_keep,
            VideoAudioMode.MUTE_AUDIO to R.string.audio_mute_export,
            VideoAudioMode.EXTRACT_AUDIO_ONLY to R.string.audio_extract_only
        )
        audioOptions.forEach { (mode, labelRes) ->
            FilterChip(
                selected = state.audioMode == mode,
                onClick = { onSelectAudioMode(mode) },
                label = { Text(stringResource(labelRes), maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudioColors.ElectricCyanContainer,
                    selectedLabelColor = StudioColors.ElectricCyan,
                    containerColor = StudioColors.ObsidianDeep,
                    labelColor = StudioColors.TextSecondary
                )
            )
        }
    }

    if (state.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) {
        Text(
            text = stringResource(R.string.audio_extract_note),
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.WarningAmber
        )
    }
}

@Composable
private fun SkinToneProtectCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.ObsidianDeep)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.ElevatedSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FaceRetouchingNatural,
                    contentDescription = null,
                    tint = StudioColors.ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.param_skin_protect),
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = stringResource(R.string.param_skin_protect_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioColors.OnElectricCyan,
                checkedTrackColor = StudioColors.ElectricCyan,
                uncheckedThumbColor = StudioColors.TextSecondary,
                uncheckedTrackColor = StudioColors.ElevatedSurface
            )
        )
    }
}

@Composable
private fun GradingSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    onResetSingle: () -> Unit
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
                color = StudioColors.TextPrimary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioColors.ObsidianDeep)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .clickable { onResetSingle() }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                LtrText(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.ElectricCyan
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.ElectricCyan,
                activeTrackColor = StudioColors.ElectricCyan,
                inactiveTrackColor = StudioColors.BorderSubtle
            )
        )
    }
}

private fun formatMsShort(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
