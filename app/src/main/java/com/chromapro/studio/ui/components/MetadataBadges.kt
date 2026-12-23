package com.chromapro.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.chromapro.studio.model.ExposureZone
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.LiveLumaReading
import com.chromapro.studio.model.VideoMetadata
import com.chromapro.studio.ui.theme.ChromaColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TechnicalMetadataRow(
    metadata: VideoMetadata,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StudioBadge(text = metadata.resolutionLabel)
        StudioBadge(text = "${metadata.frameRate.roundToInt()} FPS")
        StudioBadge(
            text = if (metadata.isHdr) {
                stringResource(R.string.badge_hdr)
            } else {
                stringResource(R.string.badge_sdr)
            },
            accent = if (metadata.isHdr) ChromaColors.AmberAccent else ChromaColors.CyanAccent
        )
        StudioBadge(
            text = stringResource(R.string.luma_label, (metadata.averageLuma * 100f).roundToInt())
        )
    }
}

@Composable
fun StudioBadge(
    text: String,
    accent: Color = ChromaColors.TextSecondary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ChromaColors.SurfaceElevated.copy(alpha = 0.88f))
            .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1
        )
    }
}

/**
 * Lightweight real-time Luma & Exposure Meter bar displayed directly on the preview workspace.
 */
@Composable
fun LiveLumaExposureMeter(
    reading: LiveLumaReading,
    modifier: Modifier = Modifier
) {
    val (zoneText, zoneColor) = when (reading.zone) {
        ExposureZone.UNDEREXPOSED -> stringResource(R.string.meter_underexposed) to ChromaColors.AmberAccent
        ExposureZone.BALANCED -> stringResource(R.string.meter_balanced) to ChromaColors.EmeraldAccent
        ExposureZone.HOT_HIGHLIGHTS -> stringResource(R.string.meter_hot) to ChromaColors.RoseAccent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ChromaColors.SurfaceCard)
            .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.meter_title),
                style = MaterialTheme.typography.labelSmall,
                color = ChromaColors.TextSecondary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "IRE %d  |  %+.2f EV",
                        (reading.effectiveLuma * 100f).roundToInt(),
                        reading.estimatedEvShift
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChromaColors.TextPrimary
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

            // Luminance zone track (crushed shadows -> balanced midtones -> hot highlights)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF1E293B),
                        ChromaColors.CyanAccent.copy(alpha = 0.55f),
                        ChromaColors.EmeraldAccent.copy(alpha = 0.70f),
                        ChromaColors.AmberAccent.copy(alpha = 0.75f),
                        ChromaColors.RoseAccent.copy(alpha = 0.85f)
                    )
                ),
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )

            // Center 50% balanced tick
            val midX = size.width * 0.5f
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(midX, 0f),
                end = Offset(midX, size.height),
                strokeWidth = 1.dp.toPx()
            )

            // Live graded luma needle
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
 * Real-time Luminance Histogram scope rendered directly from locally extracted keyframe stats.
 */
@Composable
fun LumaHistogramScope(
    stats: HistogramStats,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ChromaColors.Obsidian)
            .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(10.dp))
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

            val gridColor = ChromaColors.BorderSubtle.copy(alpha = 0.45f)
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
                        ChromaColors.CyanAccent.copy(alpha = 0.55f),
                        ChromaColors.EmeraldAccent.copy(alpha = 0.65f),
                        ChromaColors.AmberAccent.copy(alpha = 0.70f)
                    )
                ),
                style = Fill
            )
        }
    }
}
