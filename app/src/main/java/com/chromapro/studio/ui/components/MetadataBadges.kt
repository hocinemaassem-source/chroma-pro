package com.chromapro.studio.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExposureZone
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.LiveLumaReading
import com.chromapro.studio.model.VideoMetadata
import com.chromapro.studio.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact modal popover displaying full technical video stream specs when tapping
 * the minimal Top Bar resolution/FPS pill (keeps the main canvas clutter-free).
 */
@Composable
fun StreamSpecsDialog(
    metadata: VideoMetadata,
    exportConfig: ExportConfig,
    aspectRatio: AspectRatioOption,
    effectiveDurationMs: Long,
    onChangeVideo: () -> Unit,
    onDismiss: () -> Unit
) {
    val bitrateMbps = if (metadata.bitrateBps > 0L) {
        String.format(Locale.US, "%.1f Mbps", metadata.bitrateBps / 1_000_000f)
    } else {
        "—"
    }
    val estBytes = exportConfig.estimateOutputSizeBytes(effectiveDurationMs)
    val outDims = exportConfig.resolveTargetDimensions(
        metadata.displayWidth,
        metadata.displayHeight,
        aspectRatio
    )
    val resolutionSpec = if (outDims != null) {
        "${metadata.displayWidth}×${metadata.displayHeight} → ${outDims.first}×${outDims.second}"
    } else {
        "${metadata.displayWidth}×${metadata.displayHeight}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.CardSurface,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextPrimary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.specs_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = metadata.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary,
                    maxLines = 1
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.ObsidianDeep)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_resolution),
                    value = resolutionSpec,
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_frame_rate),
                    value = "${metadata.frameRate.roundToInt()} fps",
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_color_space),
                    value = if (metadata.isHdr) {
                        stringResource(R.string.badge_hdr)
                    } else {
                        stringResource(R.string.badge_sdr)
                    },
                    valueColor = if (metadata.isHdr) StudioColors.WarningAmber else StudioColors.ElectricCyan,
                    isLtrValue = !metadata.isHdr
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_bitrate),
                    value = bitrateMbps,
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_duration),
                    value = formatSpecDuration(metadata.durationMs),
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_file_size),
                    value = ExportConfig.formatBytes(metadata.fileSizeBytes),
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_est_export),
                    value = "~${ExportConfig.formatBytes(estBytes)}",
                    valueColor = StudioColors.SuccessGreen,
                    isLtrValue = true
                )
                HorizontalDivider(color = StudioColors.BorderSubtle)
                SpecKeyValueRow(
                    label = stringResource(R.string.specs_avg_luma),
                    value = "${(metadata.averageLuma * 100f).roundToInt()}%",
                    isLtrValue = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_close),
                    color = StudioColors.ElectricCyan
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onChangeVideo()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_change_video))
            }
        }
    )
}

@Composable
private fun SpecKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = StudioColors.TextPrimary,
    isLtrValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSecondary
        )
        if (isLtrValue) {
            LtrText(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor
            )
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

private fun formatSpecDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun StudioBadge(
    text: String,
    accent: Color = StudioColors.TextSecondary,
    modifier: Modifier = Modifier,
    isLtr: Boolean = false,
    containerColor: Color = StudioColors.ElevatedSurface.copy(alpha = 0.90f)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (isLtr) {
            LtrText(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact real-time Luma & Exposure Meter bar displayed inside the Color & Tone tab.
 */
@Composable
fun LiveLumaExposureMeter(
    reading: LiveLumaReading,
    modifier: Modifier = Modifier
) {
    val (zoneText, zoneColor) = when (reading.zone) {
        ExposureZone.UNDEREXPOSED -> stringResource(R.string.meter_underexposed) to StudioColors.WarningAmber
        ExposureZone.BALANCED -> stringResource(R.string.meter_balanced) to StudioColors.SuccessGreen
        ExposureZone.HOT_HIGHLIGHTS -> stringResource(R.string.meter_hot) to StudioColors.DestructiveRed
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.ObsidianDeep)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.meter_title),
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextSecondary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LtrText(
                    text = String.format(
                        Locale.US,
                        "IRE %d • %+.2f EV",
                        (reading.effectiveLuma * 100f).roundToInt(),
                        reading.estimatedEvShift
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = zoneText,
                    style = MaterialTheme.typography.labelSmall,
                    color = zoneColor
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val barH = 6.dp.toPx()
            val barTop = (size.height - barH) / 2f

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF1E293B),
                        StudioColors.ElectricCyan.copy(alpha = 0.55f),
                        StudioColors.SuccessGreen.copy(alpha = 0.72f),
                        StudioColors.WarningAmber.copy(alpha = 0.78f),
                        StudioColors.DestructiveRed.copy(alpha = 0.85f)
                    )
                ),
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )

            val midX = size.width * 0.5f
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(midX, 0f),
                end = Offset(midX, size.height),
                strokeWidth = 1.dp.toPx()
            )

            val needleX = (reading.effectiveLuma.coerceIn(0.02f, 0.98f)) * size.width
            drawRoundRect(
                color = zoneColor,
                topLeft = Offset(needleX - 2.5.dp.toPx(), 0f),
                size = Size(5.dp.toPx(), size.height),
                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
            )
        }
    }
}

/**
 * Compact Luminance Histogram scope rendered as a non-blocking translucent Floating HUD overlay.
 */
@Composable
fun LumaHistogramScope(
    stats: HistogramStats,
    modifier: Modifier = Modifier,
    translucent: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (translucent) StudioColors.ObsidianDeep.copy(alpha = 0.72f)
                else StudioColors.ObsidianDeep
            )
            .border(1.dp, StudioColors.BorderSubtle.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bins = stats.lumaHistogram
            if (bins.isEmpty()) return@Canvas

            val cols = 64
            val grouped = FloatArray(cols)
            var peak = 1f
            for (c in 0 until cols) {
                var sum = 0f
                val start = c * 4
                for (k in 0 until 4) {
                    sum += bins[start + k]
                }
                grouped[c] = sum
                if (sum > peak) peak = sum
            }

            val gridColor = StudioColors.BorderSubtle.copy(alpha = 0.50f)
            for (g in 1..3) {
                val x = size.width * (g / 4f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }

            val path = Path().apply {
                moveTo(0f, size.height)
                for (c in 0 until cols) {
                    val x = (c.toFloat() / (cols - 1).toFloat()) * size.width
                    val normalized = (grouped[c] / peak).coerceIn(0f, 1f)
                    val y = size.height - (normalized * (size.height - 4f))
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }

            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        StudioColors.ElectricCyan.copy(alpha = 0.65f),
                        StudioColors.SuccessGreen.copy(alpha = 0.70f),
                        StudioColors.WarningAmber.copy(alpha = 0.75f)
                    )
                ),
                style = Fill
            )
        }
    }
}
