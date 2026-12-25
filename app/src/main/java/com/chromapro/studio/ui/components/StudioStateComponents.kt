package com.chromapro.studio.ui.components

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.security.ExportHistoryEntry
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Strictly LTR-isolated text composable with tabular numerals (`tnum`) so technical values
 * such as `1080p • 60fps`, `00:02 / 00:15`, `2.3 MB`, `-78%`, and API keys never scramble in Arabic RTL.
 */
@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = StudioColors.TextPrimary,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            style = style.copy(
                textDirection = TextDirection.Ltr,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign
        )
    }
}

/**
 * Wraps any technical sub-layout (such as a size transition row or API key field) in strict LTR layout direction.
 */
@Composable
fun LtrBox(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier, contentAlignment = contentAlignment) {
            content()
        }
    }
}

/**
 * Lightweight, OOM-safe Compose media thumbnail loader for History & Quick Recent cards.
 * Runs off the main thread on Dispatchers.IO and returns null safely if the URI is unavailable or audio-only.
 */
@Composable
fun rememberMediaThumbnail(
    uriString: String,
    mediaType: ExportMediaType
): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, key1 = uriString, key2 = mediaType) {
        if (mediaType == ExportMediaType.AUDIO || uriString.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(160, 160), null)
                } else if (mediaType == ExportMediaType.IMAGE) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }
}

/**
 * Rounded media thumbnail tile with automatic crisp vector fallback for audio or missing media.
 */
@Composable
fun MediaThumbnailTile(
    uriString: String,
    mediaType: ExportMediaType,
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val thumb by rememberMediaThumbnail(uriString = uriString, mediaType = mediaType)
    val fallbackIcon = when (mediaType) {
        ExportMediaType.VIDEO -> Icons.Rounded.Movie
        ExportMediaType.AUDIO -> Icons.Rounded.AudioFile
        ExportMediaType.IMAGE -> Icons.Rounded.Image
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(StudioColors.ElevatedSurface)
            .border(1.dp, StudioColors.BorderSubtle, shape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Compact corner media indicator badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(StudioColors.ObsidianDeep.copy(alpha = 0.80f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = StudioColors.ElectricCyan,
                    modifier = Modifier.size(12.dp)
                )
            }
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = StudioColors.ElectricCyan,
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}

/**
 * Sleek single-line on-device privacy badge with rounded vector shield icon (zero emojis).
 */
@Composable
fun StudioPrivacyBadge(
    text: String = stringResource(R.string.privacy_badge_compact),
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = null,
            tint = StudioColors.SuccessGreen,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Compact "Quick Recent" preview strip for Video and Photos Home Hubs when export history exists.
 */
@Composable
fun QuickRecentExportsStrip(
    entries: List<ExportHistoryEntry>,
    onOpenEntry: (Uri, String) -> Unit,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.quick_recent_title),
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = onViewAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_view_all),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.ElectricCyan,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            entries.take(5).forEach { entry ->
                val savedPct = entry.savingsPercent()
                Row(
                    modifier = Modifier
                        .width(214.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.CardSurface)
                        .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onOpenEntry(Uri.parse(entry.uriString), entry.mimeType) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MediaThumbnailTile(
                        uriString = entry.uriString,
                        mediaType = entry.mediaType,
                        size = 44.dp,
                        cornerRadius = 10.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = entry.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LtrText(
                                text = ExportConfig.formatBytes(entry.outputSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextSecondary
                            )
                            if (savedPct > 0) {
                                LtrText(
                                    text = "-$savedPct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.SuccessGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact geometric H play-prism vector emblem matching the flagship adaptive launcher icon.
 * Drawn purely with Canvas vector paths (zero bitmap blur, scales cleanly at any DPI).
 */
@Composable
fun StudioBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.72f)) {
            val w = this.size.width
            val h = this.size.height
            val grad = Brush.linearGradient(
                colors = listOf(Color(0xFF00F0FF), StudioColors.ElectricCyan, Color(0xFF2563EB)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )

            // Left vertical pillar of H
            val leftPillar = Path().apply {
                moveTo(w * 0.14f, h * 0.08f)
                lineTo(w * 0.34f, h * 0.08f)
                lineTo(w * 0.34f, h * 0.92f)
                lineTo(w * 0.14f, h * 0.92f)
                close()
            }
            drawPath(leftPillar, brush = grad)

            // Right vertical pillar of H
            val rightPillar = Path().apply {
                moveTo(w * 0.68f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.92f)
                lineTo(w * 0.68f, h * 0.92f)
                close()
            }
            drawPath(rightPillar, brush = grad)

            // Center right-pointing play prism bridge
            val playPrism = Path().apply {
                moveTo(w * 0.30f, h * 0.40f)
                lineTo(w * 0.44f, h * 0.40f)
                lineTo(w * 0.44f, h * 0.28f)
                lineTo(w * 0.78f, h * 0.50f)
                lineTo(w * 0.44f, h * 0.72f)
                lineTo(w * 0.44f, h * 0.60f)
                lineTo(w * 0.30f, h * 0.60f)
                close()
            }
            drawPath(playPrism, brush = grad)

            // Inner dark diamond + subtle cyan sparkle core
            val cutout = Path().apply {
                moveTo(w * 0.49f, h * 0.42f)
                lineTo(w * 0.64f, h * 0.50f)
                lineTo(w * 0.49f, h * 0.58f)
                close()
            }
            drawPath(cutout, color = StudioColors.ObsidianDeep)

            drawCircle(
                color = Color(0xFFA5F3FC),
                radius = w * 0.038f,
                center = Offset(w * 0.54f, h * 0.50f)
            )
        }
    }
}

/**
 * Reusable subtle skeleton / loading card for async inspection & processing states.
 */
@Composable
fun StudioLoadingCard(
    message: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "studio_skeleton_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.2.dp,
                color = StudioColors.ElectricCyan,
                trackColor = StudioColors.BorderSubtle
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = StudioColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(StudioColors.ElevatedSurface.copy(alpha = pulseAlpha))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(StudioColors.ElevatedSurface.copy(alpha = pulseAlpha * 0.8f))
        )
    }
}

/**
 * Clean 60-30-10 Empty State Hub Card (flat CardSurface + crisp 1dp BorderSubtle, no cliché gradients).
 */
@Composable
fun StudioEmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    primaryActionLabel: String,
    primaryActionIcon: ImageVector,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    footnoteText: String? = null,
    footnoteIcon: ImageVector? = null,
    footnoteTint: Color = StudioColors.SuccessGreen
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(StudioColors.ElevatedSurface)
                .border(1.dp, StudioColors.BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StudioColors.ElectricCyan,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = StudioColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = StudioColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = onPrimaryAction,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.ElectricCyan,
                contentColor = StudioColors.OnElectricCyan
            ),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = StudioColors.OnElectricCyan
                )
            } else {
                Icon(
                    imageVector = primaryActionIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = primaryActionLabel,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!footnoteText.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.ObsidianDeep)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = footnoteIcon ?: Icons.Rounded.Info,
                    contentDescription = null,
                    tint = footnoteTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = footnoteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Reusable semantic Error Banner with optional Retry button and accessible 48dp dismiss touch target.
 */
@Composable
fun StudioErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.DestructiveRedContainer)
            .border(1.dp, StudioColors.DestructiveRed.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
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
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (onRetry != null) {
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = StudioColors.ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_retry),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.ElectricCyan,
                    maxLines = 1
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = StudioColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Sleek dark elevated SnackbarHost styled with 1dp BorderSubtle & Electric Cyan action accent.
 */
@Composable
fun StudioSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) { data ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.ElevatedSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            data.visuals.actionLabel?.let { label ->
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = { data.performAction() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.ElectricCyan,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
