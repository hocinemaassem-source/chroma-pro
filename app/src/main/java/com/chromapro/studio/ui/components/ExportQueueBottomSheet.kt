package com.chromapro.studio.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.media.ExportQueueItemState
import com.chromapro.studio.media.ExportQueueSnapshot
import com.chromapro.studio.media.QueueItemStatus
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.ui.theme.StudioColors

/**
 * Interactive Export Queue Bottom Sheet (`طابور التصدير`) connected to the Top Bar Queue icon & cyan badge.
 * Displays the active exporting job, allows safely removing pending queued items, and provides a polished
 * Empty State plus quick navigation to History.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportQueueBottomSheet(
    queueSnapshot: ExportQueueSnapshot,
    onCancelActiveExport: () -> Unit,
    onRemovePendingItem: (String) -> Unit,
    onClearFinishedQueue: () -> Unit,
    onShareBatchUris: (List<Uri>) -> Unit,
    onOpenFullHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val runningItem = queueSnapshot.items.firstOrNull { it.status == QueueItemStatus.RUNNING }
    val queuedItems = queueSnapshot.items.filter { it.status == QueueItemStatus.QUEUED }
    val finishedItems = queueSnapshot.items.filter {
        it.status == QueueItemStatus.COMPLETED ||
            it.status == QueueItemStatus.FAILED ||
            it.status == QueueItemStatus.CANCELLED
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioColors.CardSurface,
        contentColor = StudioColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueuePlayNext,
                        contentDescription = null,
                        tint = StudioColors.ElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.queue_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioColors.TextPrimary
                    )
                }

                if (!queueSnapshot.isRunning && finishedItems.isNotEmpty()) {
                    TextButton(
                        onClick = onClearFinishedQueue,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear),
                            color = StudioColors.TextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (queueSnapshot.items.isEmpty()) {
                // Polished Empty State
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(StudioColors.ObsidianDeep)
                        .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(StudioColors.CardSurface)
                            .border(1.dp, StudioColors.BorderSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueuePlayNext,
                            contentDescription = null,
                            tint = StudioColors.ElectricCyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.queue_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.queue_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // 1. Active Exporting Job Card
                if (runningItem != null) {
                    Text(
                        text = stringResource(R.string.queue_active_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.ElectricCyan
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.ElectricCyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QueueMediaIconTile(mediaType = runningItem.mediaType, active = true)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = runningItem.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StudioColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (runningItem.presetLabel.isNotBlank()) {
                                    LtrText(
                                        text = runningItem.presetLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioColors.TextSecondary
                                    )
                                }
                            }
                            LtrText(
                                text = "${runningItem.progressPercent.coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.ElectricCyan
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (runningItem.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = StudioColors.ElectricCyan,
                            trackColor = StudioColors.BorderSubtle
                        )

                        OutlinedButton(
                            onClick = onCancelActiveExport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel_active),
                                color = StudioColors.DestructiveRed,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // 2. Pending / Queued Items (with safe 48dp per-item Remove)
                if (queuedItems.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.queue_pending_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.TextPrimary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        queuedItems.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StudioColors.ObsidianDeep)
                                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QueueMediaIconTile(mediaType = item.mediaType, active = false)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.presetLabel.isNotBlank()) {
                                        LtrText(
                                            text = item.presetLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioColors.TextSecondary
                                        )
                                    }
                                }
                                StudioBadge(
                                    text = stringResource(R.string.status_queued),
                                    accent = StudioColors.TextSecondary
                                )
                                IconButton(
                                    onClick = { onRemovePendingItem(item.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_remove_from_queue),
                                        tint = StudioColors.DestructiveRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Recent Completed / Failed / Cancelled items in this queue session
                if (finishedItems.isNotEmpty()) {
                    if (runningItem != null || queuedItems.isNotEmpty()) {
                        HorizontalDivider(color = StudioColors.BorderSubtle)
                    }
                    Text(
                        text = stringResource(R.string.queue_finished_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.TextSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        finishedItems.forEach { item ->
                            FinishedQueueItemRow(item = item)
                        }
                    }

                    val completedImageUris = finishedItems
                        .filter { it.status == QueueItemStatus.COMPLETED && it.mediaType == ExportMediaType.IMAGE }
                        .mapNotNull { it.savedUri }
                    if (!queueSnapshot.isRunning && completedImageUris.size > 1) {
                        OutlinedButton(
                            onClick = { onShareBatchUris(completedImageUris) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_share_all))
                        }
                    }
                }
            }

            // Quick link to Full History tab
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenFullHistory()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = StudioColors.ElectricCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_open_history),
                    color = StudioColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FinishedQueueItemRow(item: ExportQueueItemState) {
    val (statusLabel, statusColor) = when (item.status) {
        QueueItemStatus.COMPLETED -> stringResource(R.string.status_completed) to StudioColors.SuccessGreen
        QueueItemStatus.FAILED -> stringResource(R.string.status_failed) to StudioColors.DestructiveRed
        QueueItemStatus.CANCELLED -> stringResource(R.string.status_cancelled) to StudioColors.WarningAmber
        else -> stringResource(R.string.status_queued) to StudioColors.TextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.ObsidianDeep)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QueueMediaIconTile(mediaType = item.mediaType, active = false)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.outputFileName ?: item.title,
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.DestructiveRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (item.presetLabel.isNotBlank()) {
                LtrText(
                    text = item.presetLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextSecondary
                )
            }
        }
        StudioBadge(text = statusLabel, accent = statusColor)
    }
}

@Composable
private fun QueueMediaIconTile(
    mediaType: ExportMediaType,
    active: Boolean
) {
    val icon = when (mediaType) {
        ExportMediaType.VIDEO -> Icons.Rounded.Movie
        ExportMediaType.AUDIO -> Icons.Rounded.AudioFile
        ExportMediaType.IMAGE -> Icons.Rounded.Image
    }
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) StudioColors.ElectricCyanContainer else StudioColors.CardSurface),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) StudioColors.ElectricCyan else StudioColors.TextSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}
