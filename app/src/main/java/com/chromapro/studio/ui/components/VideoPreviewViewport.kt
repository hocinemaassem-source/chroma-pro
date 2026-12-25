package com.chromapro.studio.ui.components

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.chromapro.studio.R
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.LiveLumaReading
import com.chromapro.studio.ui.theme.StudioColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-Focus Pro Video Preview Canvas with:
 * - Expanded 4:3 vertical breathing room
 * - Direct Hold-to-Compare on the video surface (press & hold previews ungraded original)
 * - Semi-transparent Obsidian Glass Floating HUD pills (44dp targets):
 *     Histogram Toggle (renders compact top-corner translucent scope), Split Compare,
 *     Hold-Original indicator, Mute/Unmute, and Capture Frame
 * - Dedicated Full-Width Precision Scrubber Row with 48dp Play/Pause + LTR-isolated timestamps
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewViewport(
    player: ExoPlayer,
    compareSplitEnabled: Boolean,
    splitPosition: Float,
    holdOriginal: Boolean,
    isMuted: Boolean,
    showHistogramOverlay: Boolean,
    isCapturingFrame: Boolean,
    histogramStats: HistogramStats?,
    liveLumaReading: LiveLumaReading?,
    onToggleCompare: () -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldOriginalChange: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onToggleHistogramOverlay: () -> Unit,
    onExtractFrameToImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var viewportWidthPx by remember { mutableFloatStateOf(1f) }
    val density = LocalDensity.current

    LaunchedEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        try {
            while (true) {
                currentPosMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.coerceAtLeast(0L)
                isPlaying = player.isPlaying
                delay(120L)
            }
        } finally {
            player.removeListener(listener)
        }
    }

    val glassBg = StudioColors.ObsidianDeep.copy(alpha = 0.74f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Expanded Video Canvas with Direct Hold-to-Compare & Floating Glass HUD
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(18.dp))
                .onSizeChanged { viewportWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(compareSplitEnabled) {
                    if (compareSplitEnabled) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val normalized = (change.position.x / viewportWidthPx).coerceIn(0.05f, 0.95f)
                            onSplitPositionChange(normalized)
                        }
                    } else {
                        // Direct Press & Hold anywhere on the preview canvas to compare original ungraded frame
                        detectTapGestures(
                            onPress = {
                                onHoldOriginalChange(true)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    onHoldOriginalChange(false)
                                }
                            }
                        )
                    }
                }
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.player = player
                    }
                },
                update = { view ->
                    if (view.player !== player) {
                        view.player = player
                    }
                }
            )

            // Interactive tactile Before/After split handle synced with GPU shader
            if (compareSplitEnabled && !holdOriginal) {
                val handleRadiusPx = with(density) { 16.dp.toPx() }
                val handleOffsetX = ((splitPosition * viewportWidthPx) - handleRadiusPx).roundToInt()

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(handleOffsetX, 0) }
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

            // Top-corner translucent Floating Histogram HUD (OFF by default, non-blocking)
            if (showHistogramOverlay && histogramStats != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .width(136.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    LumaHistogramScope(
                        stats = histogramStats,
                        translucent = true,
                        modifier = Modifier.height(44.dp)
                    )
                    if (liveLumaReading?.isHighlightClippingWarning == true) {
                        StudioBadge(
                            text = stringResource(R.string.badge_clip_warning),
                            accent = StudioColors.DestructiveRed,
                            containerColor = glassBg
                        )
                    }
                }
            }

            // Top HUD comparison state pills
            if (holdOriginal) {
                StudioBadge(
                    text = stringResource(R.string.badge_before),
                    accent = StudioColors.WarningAmber,
                    containerColor = glassBg,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                )
            } else if (compareSplitEnabled) {
                StudioBadge(
                    text = stringResource(R.string.badge_before),
                    accent = StudioColors.TextPrimary,
                    containerColor = glassBg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                if (!showHistogramOverlay) {
                    StudioBadge(
                        text = stringResource(R.string.badge_after),
                        accent = StudioColors.ElectricCyan,
                        containerColor = glassBg,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }
            }

            // Bottom Floating Obsidian Glass HUD Pill Strip (44dp accessible icon targets)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glassBg)
                    .border(1.dp, StudioColors.BorderSubtle.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Floating Histogram Toggle
                HudIconPillButton(
                    icon = Icons.Rounded.BarChart,
                    contentDescription = stringResource(R.string.action_histogram_overlay),
                    tint = if (showHistogramOverlay) StudioColors.ElectricCyan else StudioColors.TextPrimary,
                    active = showHistogramOverlay,
                    onClick = onToggleHistogramOverlay
                )

                // Split Compare Toggle
                HudIconPillButton(
                    icon = Icons.Rounded.Compare,
                    contentDescription = stringResource(R.string.action_compare),
                    tint = if (compareSplitEnabled) StudioColors.ElectricCyan else StudioColors.TextPrimary,
                    active = compareSplitEnabled,
                    onClick = onToggleCompare
                )

                // Hold-to-Compare indicator & tactile press-and-hold trigger
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (holdOriginal) StudioColors.WarningAmberContainer else Color.Transparent
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onHoldOriginalChange(true)
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        onHoldOriginalChange(false)
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.action_hold_original),
                        tint = if (holdOriginal) StudioColors.WarningAmber else StudioColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Mute / Unmute
                HudIconPillButton(
                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(if (isMuted) R.string.action_unmute else R.string.action_mute),
                    tint = if (isMuted) StudioColors.DestructiveRed else StudioColors.TextPrimary,
                    active = isMuted,
                    activeContainer = StudioColors.DestructiveRedContainer,
                    onClick = onToggleMute
                )

                // Capture Frame -> Photos
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCapturingFrame) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = StudioColors.ElectricCyan
                        )
                    } else {
                        HudIconPillButton(
                            icon = Icons.Rounded.PhotoCamera,
                            contentDescription = stringResource(R.string.action_extract_frame),
                            tint = StudioColors.TextPrimary,
                            active = false,
                            onClick = onExtractFrameToImage
                        )
                    }
                }
            }
        }

        // Dedicated Full-Width Precision Scrubber Row (48dp Play/Pause + Cyan Scrubber + LTR Timestamps)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.CardSurface)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    if (player.isPlaying) player.pause() else player.play()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StudioColors.ElevatedSurface)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play
                    ),
                    tint = StudioColors.ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { fraction ->
                        if (durationMs > 0L) {
                            player.seekTo((fraction * durationMs).toLong())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = StudioColors.ElectricCyan,
                        activeTrackColor = StudioColors.ElectricCyan,
                        inactiveTrackColor = StudioColors.BorderSubtle
                    )
                )
            }

            // Strictly LTR-isolated tabular timestamp (`00:02 / 00:15`)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioColors.ObsidianDeep)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                LtrText(
                    text = "${formatTimeMs(currentPosMs)} / ${formatTimeMs(durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun HudIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    active: Boolean,
    onClick: () -> Unit,
    activeContainer: Color = StudioColors.ElectricCyanContainer
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeContainer else Color.Transparent)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
