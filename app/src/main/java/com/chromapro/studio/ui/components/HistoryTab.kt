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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chromapro.studio.R
import com.chromapro.studio.media.ExportQueueSnapshot
import com.chromapro.studio.media.QueueItemStatus
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.security.ExportHistoryEntry
import com.chromapro.studio.security.ExportMediaType
import com.chromapro.studio.ui.theme.StudioColors
import kotlin.math.abs

@Composable
fun HistoryTab(
    queueSnapshot: ExportQueueSnapshot,
    historyEntries: List<ExportHistoryEntry>,
    onCancelQueue: () -> Unit,
    onClearFinishedQueue: () -> Unit,
    onShareBatchUris: (List<Uri>) -> Unit,
    onOpenEntry: (Uri, String) -> Unit,
    onShareEntry: (Uri, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    var pendingDeleteEntry by remember { mutableStateOf<ExportHistoryEntry?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active / Recent Sequential Export Queue Card
        if (queueSnapshot.items.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(StudioColors.CardSurface)
                    .border(
                        1.dp,
                        if (queueSnapshot.isRunning) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.history_queue_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.history_queue_summary,
                                queueSnapshot.completedCount,
                                queueSnapshot.totalCount,
                                queueSnapshot.overallProgressPercent
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    if (queueSnapshot.isRunning) {
                        OutlinedButton(
                            onClick = onCancelQueue,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                color = StudioColors.DestructiveRed
                            )
                        }
                    } else {
                        TextButton(onClick = onClearFinishedQueue) {
                            Text(
                                text = stringResource(R.string.action_clear),
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { (queueSnapshot.overallProgressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (queueSnapshot.isRunning) StudioColors.ElectricCyan else StudioColors.SuccessGreen,
                    trackColor = StudioColors.BorderSubtle
                )

                queueSnapshot.items.forEach { item ->
                    val (statusText, statusColor) = when (item.status) {
                        QueueItemStatus.QUEUED -> stringResource(R.string.status_queued) to StudioColors.TextMuted
                        QueueItemStatus.RUNNING -> "${stringResource(R.string.status_running)} ${item.progressPercent}%" to StudioColors.ElectricCyan
                        QueueItemStatus.COMPLETED -> stringResource(R.string.status_completed) to StudioColors.SuccessGreen
                        QueueItemStatus.FAILED -> stringResource(R.string.status_failed) to StudioColors.DestructiveRed
                        QueueItemStatus.CANCELLED -> stringResource(R.string.status_cancelled) to StudioColors.WarningAmber
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.ObsidianDeep)
                            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StudioBadge(text = statusText, accent = statusColor)
                    }
                }

                val completedImageUris = queueSnapshot.items
                    .filter { it.status == QueueItemStatus.COMPLETED && it.mediaType == ExportMediaType.IMAGE }
                    .mapNotNull { it.savedUri }
                if (!queueSnapshot.isRunning && completedImageUris.size > 1) {
                    OutlinedButton(
                        onClick = { onShareBatchUris(completedImageUris) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_share_all))
                    }
                }
            }
        }

        // Recent Exports Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.history_recent_title),
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.TextPrimary
            )
            if (historyEntries.isNotEmpty()) {
                TextButton(
                    onClick = { showClearAllConfirm = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_clear),
                        color = StudioColors.DestructiveRed,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (historyEntries.isEmpty()) {
            // Polished Empty State Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(StudioColors.CardSurface)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(StudioColors.ElevatedSurface)
                        .border(1.dp, StudioColors.BorderSubtle, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = StudioColors.ElectricCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.history_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.history_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            historyEntries.forEach { entry ->
                HistoryExportCard(
                    entry = entry,
                    onOpen = { onOpenEntry(Uri.parse(entry.uriString), entry.mimeType) },
                    onShare = { onShareEntry(Uri.parse(entry.uriString), entry.mimeType) },
                    onRequestDelete = { pendingDeleteEntry = entry }
                )
            }
        }
    }

    // Explicit Delete Confirmation Dialog (Single Entry)
    val toDelete = pendingDeleteEntry
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            containerColor = StudioColors.CardSurface,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.history_delete_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_delete_message, toDelete.displayName),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(toDelete.id)
                        pendingDeleteEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.DestructiveRed,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = StudioColors.TextSecondary
                    )
                }
            }
        )
    }

    // Explicit Clear All Confirmation Dialog
    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = StudioColors.CardSurface,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.history_clear_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_clear_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearAllConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.DestructiveRed,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = stringResource(R.string.action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = StudioColors.TextSecondary
                    )
                }
            }
        )
    }
}

/**
 * Scannable Vertical Studio Card (#121A28 surface, 1dp #233044 border):
 * - Rounded 56dp thumbnail preview on the start side
 * - Strictly LTR-isolated green savings badge (-78%)
 * - BiDi-safe size transition row (`2.3 MB -> 503 KB`) + specs
 * - 3 distinct 48dp accessible vector icon actions: Open, Share, Delete
 */
@Composable
private fun HistoryExportCard(
    entry: ExportHistoryEntry,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val savedPct = entry.savingsPercent()
    val sizeTransition = if (entry.originalSizeBytes > 0L) {
        "${ExportConfig.formatBytes(entry.originalSizeBytes)} → ${ExportConfig.formatBytes(entry.outputSizeBytes)}"
    } else {
        ExportConfig.formatBytes(entry.outputSizeBytes)
    }
    val specsSummary = listOf(entry.resolutionLabel, entry.formatLabel)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MediaThumbnailTile(
                uriString = entry.uriString,
                mediaType = entry.mediaType,
                size = 56.dp,
                cornerRadius = 12.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (savedPct != 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val isSaved = savedPct > 0
                        StudioBadge(
                            text = if (isSaved) "-$savedPct%" else "+${abs(savedPct)}%",
                            accent = if (isSaved) StudioColors.SuccessGreen else StudioColors.WarningAmber,
                            isLtr = true,
                            containerColor = if (isSaved) StudioColors.SuccessGreenContainer else StudioColors.WarningAmberContainer
                        )
                    }
                }

                // BiDi-safe strictly LTR-isolated size transition row
                LtrText(
                    text = sizeTransition,
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.TextPrimary
                )

                if (specsSummary.isNotBlank()) {
                    LtrText(
                        text = specsSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextSecondary
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderSubtle)

        // 3 distinct 48dp accessible vector actions: Open, Share, Delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpen,
                    modifier = Modifier.height(48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = StudioColors.ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_open_gallery),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.ElectricCyan
                    )
                }

                TextButton(
                    onClick = onShare,
                    modifier = Modifier.height(48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_share),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextPrimary
                    )
                }
            }

            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = StudioColors.DestructiveRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
