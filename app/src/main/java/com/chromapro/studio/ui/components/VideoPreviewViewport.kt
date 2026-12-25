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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import com.chromapro.studio.ui.theme.ChromaColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 11f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(16.dp))
                .onSizeChanged { viewportWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(compareSplitEnabled) {
                    if (compareSplitEnabled) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val normalized = (change.position.x / viewportWidthPx).coerceIn(0.05f, 0.95f)
                            onSplitPositionChange(normalized)
                        }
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

            // Interactive tactile Before/After split slider handle synced with GPU shader
            if (compareSplitEnabled && !holdOriginal) {
                val handleRadiusPx = with(density) { 16.dp.toPx() }
                val handleOffsetX = ((splitPosition * viewportWidthPx) - handleRadiusPx).roundToInt()

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(handleOffsetX, 0) }
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ChromaColors.Obsidian.copy(alpha = 0.85f))
                        .border(1.5.dp, ChromaColors.CyanAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = ChromaColors.CyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Toggleable lightweight Live Luma Histogram Overlay + Highlight Clipping Warning
            if (showHistogramOverlay && histogramStats != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .width(126.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    if (liveLumaReading?.isHighlightClippingWarning == true) {
                        StudioBadge(
                            text = stringResource(R.string.badge_clip_warning),
                            accent = ChromaColors.RoseAccent
                        )
                    }
                    LumaHistogramScope(
                        stats = histogramStats,
                        modifier = Modifier.height(42.dp)
                    )
                }
            }

            // Split Compare / Hold Original HUD badges
            if (holdOriginal) {
                StudioBadge(
                    text = stringResource(R.string.badge_before),
                    accent = ChromaColors.AmberAccent,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                )
            } else if (compareSplitEnabled) {
                StudioBadge(
                    text = stringResource(R.string.badge_before),
                    accent = ChromaColors.TextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                StudioBadge(
                    text = stringResource(R.string.badge_after),
                    accent = ChromaColors.CyanAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }
        }

        // Live Luma / Exposure Meter Bar
        if (liveLumaReading != null) {
            LiveLumaExposureMeter(reading = liveLumaReading)
        }

        // Transport bar: Play/Pause + Scrubber + Mute + Split Compare + Hold Original
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            IconButton(
                onClick = {
                    if (player.isPlaying) player.pause() else player.play()
                },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ChromaColors.SurfaceElevated)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play
                    ),
                    tint = ChromaColors.CyanAccent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = formatTimeMs(currentPosMs),
                style = MaterialTheme.typography.labelSmall,
                color = ChromaColors.TextSecondary
            )

            Slider(
                value = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                onValueChange = { fraction ->
                    if (durationMs > 0L) {
                        player.seekTo((fraction * durationMs).toLong())
                    }
                },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = ChromaColors.CyanAccent,
                    activeTrackColor = ChromaColors.CyanAccent,
                    inactiveTrackColor = ChromaColors.BorderSubtle
                )
            )

            Text(
                text = formatTimeMs(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = ChromaColors.TextMuted
            )

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ChromaColors.SurfaceElevated)
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(
                        if (isMuted) R.string.action_unmute else R.string.action_mute
                    ),
                    tint = if (isMuted) ChromaColors.RoseAccent else ChromaColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }

            FilledIconToggleButton(
                checked = compareSplitEnabled,
                onCheckedChange = { onToggleCompare() },
                modifier = Modifier.size(34.dp),
                colors = IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = ChromaColors.SurfaceElevated,
                    contentColor = ChromaColors.TextSecondary,
                    checkedContainerColor = ChromaColors.CyanMuted,
                    checkedContentColor = ChromaColors.CyanAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compare,
                    contentDescription = stringResource(R.string.action_compare),
                    modifier = Modifier.size(17.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (holdOriginal) ChromaColors.AmberMuted else ChromaColors.SurfaceElevated
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onHoldOriginalChange(true)
                                tryAwaitRelease()
                                onHoldOriginalChange(false)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = stringResource(R.string.action_hold_original),
                    tint = if (holdOriginal) ChromaColors.AmberAccent else ChromaColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Quick Pro Tools Strip: Live Scope Toggle + Extract Frame to Image Studio
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onToggleHistogramOverlay,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = if (showHistogramOverlay) ChromaColors.CyanAccent else ChromaColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_histogram_overlay),
                    color = if (showHistogramOverlay) ChromaColors.CyanAccent else ChromaColors.TextPrimary,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onExtractFrameToImage,
                enabled = !isCapturingFrame,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isCapturingFrame) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = ChromaColors.CyanAccent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = ChromaColors.AmberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_extract_frame),
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}
