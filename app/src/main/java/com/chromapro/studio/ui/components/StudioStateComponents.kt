package com.chromapro.studio.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.ui.theme.StudioColors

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
        // Subtle skeleton shimmer bars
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
            Icon(
                imageVector = primaryActionIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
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
