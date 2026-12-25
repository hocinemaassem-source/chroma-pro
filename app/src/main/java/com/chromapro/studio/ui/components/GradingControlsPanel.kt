package com.chromapro.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.PresetKind
import com.chromapro.studio.ui.theme.ChromaColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GradingControlsPanel(
    state: StudioUiState,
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
    val tabs = StudioTab.entries
    val selectedIndex = tabs.indexOf(state.activeTab).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ChromaColors.SurfaceCard)
            .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(18.dp))
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = ChromaColors.SurfaceDark,
            contentColor = ChromaColors.CyanAccent,
            edgePadding = 8.dp,
            indicator = { tabPositions ->
                if (selectedIndex < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedIndex]),
                        color = ChromaColors.CyanAccent
                    )
                }
            }
        ) {
            tabs.forEach { tab ->
                val titleRes = when (tab) {
                    StudioTab.AI_BRAIN -> R.string.tab_ai
                    StudioTab.COLOR_TONE -> R.string.tab_color
                    StudioTab.LUTS_PRESETS -> R.string.tab_luts
                    StudioTab.TRIM_AUDIO -> R.string.tab_trim_audio
                    StudioTab.FRAMING -> R.string.tab_framing
                }
                Tab(
                    selected = state.activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = {
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    },
                    selectedContentColor = ChromaColors.CyanAccent,
                    unselectedContentColor = ChromaColors.TextSecondary
                )
            }
        }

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
                    onUpdateParams = onUpdateParams,
                    onReset = onReset
                )
                StudioTab.LUTS_PRESETS -> LutsAndPresetsTabContent(
                    state = state,
                    onSelectLut = onSelectLut,
                    onLutIntensityChange = onLutIntensityChange,
                    onUpdateParams = onUpdateParams,
                    onSaveCustomPreset = onSaveCustomPreset,
                    onApplyCustomPreset = onApplyCustomPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset
                )
                StudioTab.TRIM_AUDIO -> TrimAndAudioTabContent(
                    state = state,
                    onUpdateTrimRange = onUpdateTrimRange,
                    onApplyTrimFinished = onApplyTrimFinished,
                    onSelectAudioMode = onSelectAudioMode
                )
                StudioTab.FRAMING -> FramingTabContent(
                    state = state,
                    onSelectAspectRatio = onSelectAspectRatio
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrimAndAudioTabContent(
    state: StudioUiState,
    onUpdateTrimRange: (Long, Long) -> Unit,
    onApplyTrimFinished: () -> Unit,
    onSelectAudioMode: (VideoAudioMode) -> Unit
) {
    val totalMs = state.analysisResult?.metadata?.durationMs ?: 0L
    val startMs = state.trimRange.startMs.coerceIn(0L, totalMs)
    val endMs = if (state.trimRange.endMs <= 0L) totalMs else state.trimRange.endMs.coerceIn(startMs, totalMs)

    Text(
        text = stringResource(R.string.trim_section_title),
        style = MaterialTheme.typography.labelLarge,
        color = ChromaColors.CyanAccent
    )

    if (totalMs > 500L) {
        val clipDuration = (endMs - startMs).coerceAtLeast(0L)
        Text(
            text = stringResource(
                R.string.trim_range_label,
                formatMsShort(startMs),
                formatMsShort(endMs),
                formatMsShort(clipDuration)
            ),
            style = MaterialTheme.typography.labelSmall,
            color = ChromaColors.TextPrimary
        )

        RangeSlider(
            value = startMs.toFloat()..endMs.toFloat(),
            onValueChange = { range ->
                onUpdateTrimRange(range.start.toLong(), range.endInclusive.toLong())
            },
            onValueChangeFinished = onApplyTrimFinished,
            valueRange = 0f..totalMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = ChromaColors.CyanAccent,
                activeTrackColor = ChromaColors.CyanAccent,
                inactiveTrackColor = ChromaColors.BorderSubtle
            )
        )
    }

    HorizontalDivider(color = ChromaColors.BorderSubtle)

    Text(
        text = stringResource(R.string.audio_section_title),
        style = MaterialTheme.typography.labelLarge,
        color = ChromaColors.CyanAccent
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
                label = { Text(stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChromaColors.CyanMuted,
                    selectedLabelColor = ChromaColors.CyanAccent
                )
            )
        }
    }

    if (state.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) {
        Text(
            text = stringResource(R.string.audio_extract_note),
            style = MaterialTheme.typography.bodySmall,
            color = ChromaColors.AmberAccent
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
            modifier = Modifier.weight(1.3f),
            colors = ButtonDefaults.buttonColors(
                containerColor = ChromaColors.CyanAccent,
                contentColor = ChromaColors.Obsidian
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (state.isGrading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = ChromaColors.Obsidian
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.action_ai_grade), maxLines = 1)
        }

        OutlinedButton(
            onClick = onRunOfflineGrade,
            enabled = analysisReady && !state.isGrading,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.action_offline_grade), maxLines = 1)
        }
    }

    if (state.isAnalyzingVideo) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = ChromaColors.CyanAccent
            )
            Text(
                text = stringResource(R.string.analyzing_video),
                style = MaterialTheme.typography.bodySmall,
                color = ChromaColors.TextSecondary
            )
        }
    } else if (state.isGrading) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = ChromaColors.AmberAccent
            )
            Text(
                text = stringResource(
                    if (state.hasApiKey) R.string.grading_gemini else R.string.grading_offline
                ),
                style = MaterialTheme.typography.bodySmall,
                color = ChromaColors.AmberAccent
            )
        }
    }

    state.analysisResult?.let { analysis ->
        LumaHistogramScope(stats = analysis.histogramStats)
    }

    if (state.gradingSource != GradingSource.NONE || state.gradingParams.reasoning.isNotBlank()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ChromaColors.SurfaceElevated)
                .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (sourceLabel, accent) = when (state.gradingSource) {
                    GradingSource.GEMINI_AI -> "${stringResource(R.string.source_gemini)} (${state.geminiModelId})" to ChromaColors.CyanAccent
                    GradingSource.OFFLINE_HISTOGRAM -> stringResource(R.string.source_offline) to ChromaColors.AmberAccent
                    GradingSource.MANUAL -> stringResource(R.string.source_manual) to ChromaColors.EmeraldAccent
                    GradingSource.NONE -> "" to ChromaColors.TextSecondary
                }
                if (sourceLabel.isNotEmpty()) {
                    StudioBadge(text = sourceLabel, accent = accent)
                }
                TextButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_reset))
                }
            }

            if (state.gradingParams.reasoning.isNotBlank()) {
                Text(
                    text = state.gradingParams.reasoning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChromaColors.TextPrimary
                )
            }

            if (!state.fallbackReason.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.fallback_notice, state.fallbackReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChromaColors.AmberAccent
                )
            }
        }
    }

    SkinToneProtectRow(
        checked = state.gradingParams.skinToneProtect,
        onCheckedChange = { enabled ->
            onUpdateParams { it.copy(skinToneProtect = enabled) }
        }
    )
}

@Composable
private fun ColorToneTabContent(
    params: ColorGradingParams,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onReset) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.action_reset))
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
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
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
        style = MaterialTheme.typography.labelLarge,
        color = ChromaColors.CyanAccent
    )

    val luts = listOf(
        CinematicLutPreset.NONE to R.string.lut_none,
        CinematicLutPreset.CINEMA_TEAL_ORANGE to R.string.lut_cinema_teal,
        CinematicLutPreset.WARM_FILM to R.string.lut_warm_film,
        CinematicLutPreset.CLEAN_VLOG to R.string.lut_clean_vlog,
        CinematicLutPreset.MOODY_DARK to R.string.lut_moody_dark,
        CinematicLutPreset.VIBRANT_HDR to R.string.lut_vibrant_hdr,
        CinematicLutPreset.BW_NOIR to R.string.lut_bw_noir
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        luts.forEach { (preset, labelRes) ->
            FilterChip(
                selected = state.lutPreset == preset,
                onClick = { onSelectLut(preset) },
                label = { Text(text = stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChromaColors.CyanMuted,
                    selectedLabelColor = ChromaColors.CyanAccent
                )
            )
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

    HorizontalDivider(color = ChromaColors.BorderSubtle)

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
        OutlinedButton(
            onClick = { showSaveDialog = true },
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.action_save_preset))
        }
    }

    if (videoPresets.isEmpty()) {
        Text(
            text = stringResource(R.string.custom_presets_empty),
            style = MaterialTheme.typography.bodySmall,
            color = ChromaColors.TextSecondary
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
                    label = { Text(preset.name) },
                    trailingIcon = {
                        IconButton(
                            onClick = { onDeleteCustomPreset(preset.id) },
                            modifier = Modifier.size(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    },
                    colors = InputChipDefaults.inputChipColors(
                        containerColor = ChromaColors.SurfaceElevated,
                        labelColor = ChromaColors.TextPrimary
                    )
                )
            }
        }
    }

    SkinToneProtectRow(
        checked = state.gradingParams.skinToneProtect,
        onCheckedChange = { enabled ->
            onUpdateParams { it.copy(skinToneProtect = enabled) }
        }
    )

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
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
                            onSaveCustomPreset(presetName)
                            showSaveDialog = false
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
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun FramingTabContent(
    state: StudioUiState,
    onSelectAspectRatio: (AspectRatioOption) -> Unit
) {
    val meta = state.analysisResult?.metadata

    Text(
        text = stringResource(R.string.framing_title),
        style = MaterialTheme.typography.labelLarge,
        color = ChromaColors.CyanAccent
    )
    Text(
        text = stringResource(R.string.framing_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = ChromaColors.TextSecondary
    )

    val options = listOf(
        AspectRatioOption.ORIGINAL to R.string.ratio_original,
        AspectRatioOption.REELS_9_16 to R.string.ratio_reels,
        AspectRatioOption.YOUTUBE_16_9 to R.string.ratio_youtube,
        AspectRatioOption.SQUARE_1_1 to R.string.ratio_square,
        AspectRatioOption.PORTRAIT_4_5 to R.string.ratio_portrait
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (option, labelRes) ->
            val selected = state.aspectRatio == option
            val dims = if (meta != null) {
                state.exportConfig.resolveTargetDimensions(meta.displayWidth, meta.displayHeight, option)
                    ?: (meta.displayWidth to meta.displayHeight)
            } else {
                null
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) ChromaColors.CyanMuted.copy(alpha = 0.35f)
                        else ChromaColors.SurfaceDark
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) ChromaColors.CyanAccent else ChromaColors.BorderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectAspectRatio(option) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = null,
                        tint = if (selected) ChromaColors.CyanAccent else ChromaColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) ChromaColors.CyanAccent else ChromaColors.TextPrimary
                    )
                }
                if (dims != null) {
                    Text(
                        text = "${dims.first}×${dims.second}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChromaColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SkinToneProtectRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ChromaColors.SurfaceDark)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Face,
                contentDescription = null,
                tint = ChromaColors.AmberAccent,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.param_skin_protect),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.TextPrimary
                )
                Text(
                    text = stringResource(R.string.param_skin_protect_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChromaColors.TextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ChromaColors.Obsidian,
                checkedTrackColor = ChromaColors.CyanAccent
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
                style = MaterialTheme.typography.labelLarge,
                color = ChromaColors.TextPrimary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ChromaColors.SurfaceElevated)
                    .clickable { onResetSingle() }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChromaColors.CyanAccent
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = ChromaColors.CyanAccent,
                activeTrackColor = ChromaColors.CyanAccent,
                inactiveTrackColor = ChromaColors.BorderSubtle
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
