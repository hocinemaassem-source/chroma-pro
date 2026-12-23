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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.ui.theme.ChromaColors
import java.util.Locale

@Composable
fun GradingControlsPanel(
    state: StudioUiState,
    onSelectTab: (StudioTab) -> Unit,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onApplyLook: (ColorGradingParams) -> Unit,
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
        TabRow(
            selectedTabIndex = selectedIndex,
            containerColor = ChromaColors.SurfaceDark,
            contentColor = ChromaColors.CyanAccent,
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
                    StudioTab.DETAIL_LOOKS -> R.string.tab_detail
                }
                Tab(
                    selected = state.activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = {
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.labelLarge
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
                StudioTab.DETAIL_LOOKS -> DetailLooksTabContent(
                    params = state.gradingParams,
                    onUpdateParams = onUpdateParams,
                    onApplyLook = onApplyLook
                )
            }
        }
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
            modifier = Modifier.weight(1.35f),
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
            Text(text = stringResource(R.string.action_ai_grade))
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
            Text(text = stringResource(R.string.action_offline_grade))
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

    // Live Luminance Histogram Scope
    state.analysisResult?.let { analysis ->
        LumaHistogramScope(stats = analysis.histogramStats)
    }

    // AI / Offline Reasoning Card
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
                    GradingSource.GEMINI_AI -> stringResource(R.string.source_gemini) to ChromaColors.CyanAccent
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailLooksTabContent(
    params: ColorGradingParams,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onApplyLook: (ColorGradingParams) -> Unit
) {
    GradingSliderRow(
        label = stringResource(R.string.param_sharpness),
        value = params.sharpness,
        valueRange = ColorGradingParams.SHARPNESS_MIN..ColorGradingParams.SHARPNESS_MAX,
        valueText = String.format(Locale.US, "%d%%", (params.sharpness * 100f).toInt()),
        onValueChange = { v -> onUpdateParams { it.copy(sharpness = v) } },
        onResetSingle = { onUpdateParams { it.copy(sharpness = 0.0f) } }
    )

    SkinToneProtectRow(
        checked = params.skinToneProtect,
        onCheckedChange = { enabled ->
            onUpdateParams { it.copy(skinToneProtect = enabled) }
        }
    )

    Spacer(modifier = Modifier.height(4.dp))

    val looks = listOf(
        R.string.look_neutral to ColorGradingParams.Neutral,
        R.string.look_cinema to ColorGradingParams.CinemaTealWarm,
        R.string.look_vivid to ColorGradingParams.SocialVivid,
        R.string.look_filmic to ColorGradingParams.FilmicSoft,
        R.string.look_night to ColorGradingParams.NightRecovery
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        looks.forEach { (labelRes, lookParams) ->
            val selected = params.copy(reasoning = "") == lookParams.copy(reasoning = "")
            FilterChip(
                selected = selected,
                onClick = { onApplyLook(lookParams) },
                label = { Text(text = stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChromaColors.CyanMuted,
                    selectedLabelColor = ChromaColors.CyanAccent
                )
            )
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
