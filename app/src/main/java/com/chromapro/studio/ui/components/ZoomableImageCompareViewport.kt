package com.chromapro.studio.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ImagePreviewComparison
import com.chromapro.studio.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Before/After Split-Screen Image Comparator with synchronized Pinch-to-Zoom (1x–5x)
 * and Pan between Original and Compressed previews, plus BiDi-safe LTR size/resolution/savings HUD.
 */
@Composable
fun ZoomableImageCompareViewport(
    preview: ImagePreviewComparison?,
    splitPosition: Float,
    isBuildingPreview: Boolean,
    onSplitPositionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember(preview?.sourceUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(preview?.sourceUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(preview?.sourceUri) { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableFloatStateOf(1f) }
    var viewportHeightPx by remember { mutableFloatStateOf(1f) }
    val density = LocalDensity.current
    val glassBg = StudioColors.ObsidianDeep.copy(alpha = 0.74f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(18.dp))
                .clipToBounds()
                .onSizeChanged {
                    viewportWidthPx = it.width.toFloat().coerceAtLeast(1f)
                    viewportHeightPx = it.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        if (newScale <= 1.02f) {
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val maxX = ((newScale - 1f) * viewportWidthPx) / 2f
                            val maxY = ((newScale - 1f) * viewportHeightPx) / 2f
                            offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                        }
                    }
                }
        ) {
            if (preview != null && !preview.originalBitmap.isRecycled && !preview.compressedBitmap.isRecycled) {
                val origImage = remember(preview.originalBitmap) { preview.originalBitmap.asImageBitmap() }
                val compImage = remember(preview.compressedBitmap) { preview.compressedBitmap.asImageBitmap() }

                val transformModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )

                // Full layer: Compressed / Enhanced Output
                Image(
                    bitmap = compImage,
                    contentDescription = stringResource(R.string.badge_after),
                    contentScale = ContentScale.Fit,
                    modifier = transformModifier
                )

                // Clipped left side: Original Untouched Photo
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            clipRect(
                                left = 0f,
                                top = 0f,
                                right = size.width * splitPosition.coerceIn(0.05f, 0.95f),
                                bottom = size.height
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    Image(
                        bitmap = origImage,
                        contentDescription = stringResource(R.string.badge_before),
                        contentScale = ContentScale.Fit,
                        modifier = transformModifier
                    )
                }

                // Vertical Electric Cyan divider line + tactile 44dp drag handle
                val dividerX = (splitPosition.coerceIn(0.05f, 0.95f) * viewportWidthPx).roundToInt()
                val handleZoneHalfPx = with(density) { 22.dp.toPx() }.roundToInt()

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(dividerX - 1, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(StudioColors.ElectricCyan)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(dividerX - handleZoneHalfPx, 0) }
                        .size(44.dp)
                        .pointerInput(viewportWidthPx) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaFraction = dragAmount / viewportWidthPx
                                onSplitPositionChange((splitPosition + deltaFraction).coerceIn(0.05f, 0.95f))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(StudioColors.ObsidianDeep.copy(alpha = 0.88f))
                            .border(1.5.dp, StudioColors.ElectricCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = StudioColors.ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                StudioBadge(
                    text = stringResource(R.string.badge_before),
                    accent = StudioColors.TextPrimary,
                    containerColor = glassBg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                StudioBadge(
                    text = "${preview.actualFormat.label} • Q${preview.usedQuality}",
                    accent = StudioColors.ElectricCyan,
                    isLtr = true,
                    containerColor = glassBg,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
                if (scale > 1.05f) {
                    StudioBadge(
                        text = String.format(Locale.US, "%.1fx", scale),
                        accent = StudioColors.WarningAmber,
                        isLtr = true,
                        containerColor = glassBg,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    )
                }
            }

            if (isBuildingPreview) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassBg)
                        .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = StudioColors.ElectricCyan
                        )
                        Text(
                            text = stringResource(R.string.img_building_preview),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextPrimary
                        )
                    }
                }
            }
        }

        // BiDi-safe Original vs Compressed Size, Resolution & Savings Readout
        if (preview != null) {
            val savedPct = preview.savingsPercent
            val isSaved = savedPct >= 0
            val savingsColor = if (isSaved) StudioColors.SuccessGreen else StudioColors.WarningAmber
            val savingsBg = if (isSaved) StudioColors.SuccessGreenContainer else StudioColors.WarningAmberContainer
            val savingsBadgeText = if (isSaved) "-$savedPct%" else "+${abs(savedPct)}%"

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CardSurface)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    LtrText(
                        text = "${ExportConfig.formatBytes(preview.originalSizeBytes)} → ${ExportConfig.formatBytes(preview.compressedSizeBytes)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.TextPrimary
                    )
                    LtrText(
                        text = "${preview.originalWidth}×${preview.originalHeight} → ${preview.outputWidth}×${preview.outputHeight} • ${preview.actualFormat.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextSecondary
                    )
                }
                StudioBadge(
                    text = savingsBadgeText,
                    accent = savingsColor,
                    isLtr = true,
                    containerColor = savingsBg
                )
            }

            if (!preview.fallbackNote.isNullOrBlank()) {
                Text(
                    text = preview.fallbackNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.WarningAmber
                )
            }
        }

        Text(
            text = stringResource(R.string.img_zoom_hint),
            style = MaterialTheme.typography.labelSmall,
            color = StudioColors.TextMuted
        )
    }
}
