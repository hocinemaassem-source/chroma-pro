package com.chromapro.studio.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.chromapro.studio.ui.theme.ChromaColors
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
                    .background(ChromaColors.SurfaceCard)
                    .border(
                        1.dp,
                        if (queueSnapshot.isRunning) ChromaColors.CyanAccent else ChromaColors.BorderSubtle,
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
                    Column {
                        Text(
                            text = stringResource(R.string.history_queue_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = ChromaColors.CyanAccent
                        )
                        Text(
                            text = stringResource(
                                R.string.history_queue_summary,
                                queueSnapshot.completedCount,
                                queueSnapshot.totalCount,
                                queueSnapshot.overallProgressPercent
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = ChromaColors.TextSecondary
                        )
                    }
                    if (queueSnapshot.isRunning) {
                        OutlinedButton(onClick = onCancelQueue) {
                            Text(text = stringResource(R.string.action_cancel), color = ChromaColors.RoseAccent)
                        }
                    } else {
                        TextButton(onClick = onClearFinishedQueue) {
                            Text(text = stringResource(R.string.action_clear))
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { (queueSnapshot.overallProgressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (queueSnapshot.isRunning) ChromaColors.CyanAccent else ChromaColors.EmeraldAccent,
                    trackColor = ChromaColors.BorderSubtle
                )

                queueSnapshot.items.forEach { item ->
                    val (statusText, statusColor) = when (item.status) {
                        QueueItemStatus.QUEUED -> stringResource(R.string.status_queued) to ChromaColors.TextMuted
                        QueueItemStatus.RUNNING -> "${stringResource(R.string.status_running)} ${item.progressPercent}%" to ChromaColors.CyanAccent
                        QueueItemStatus.COMPLETED -> stringResource(R.string.status_completed) to ChromaColors.EmeraldAccent
                        QueueItemStatus.FAILED -> stringResource(R.string.status_failed) to ChromaColors.RoseAccent
                        QueueItemStatus.CANCELLED -> stringResource(R.string.status_cancelled) to ChromaColors.AmberAccent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ChromaColors.SurfaceDark)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.outputFileName ?: item.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = ChromaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!item.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = item.errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChromaColors.RoseAccent,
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_share_all))
                    }
                }
            }
        }

        // Recent Exports History Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.history_recent_title),
                style = MaterialTheme.typography.titleMedium,
                color = ChromaColors.TextPrimary
            )
            if (historyEntries.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text(text = stringResource(R.string.action_clear), color = ChromaColors.TextSecondary)
                }
            }
        }

        if (historyEntries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ChromaColors.SurfaceCard)
                    .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(18.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = ChromaColors.TextMuted,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = stringResource(R.string.history_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ChromaColors.TextPrimary
                )
                Text(
                    text = stringResource(R.string.history_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChromaColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            historyEntries.forEach { entry ->
                val uri = Uri.parse(entry.uriString)
                val icon = when (entry.mediaType) {
                    ExportMediaType.VIDEO -> Icons.Rounded.Movie
                    ExportMediaType.AUDIO -> Icons.Rounded.AudioFile
                    ExportMediaType.IMAGE -> Icons.Rounded.Image
                }
                val savedPct = entry.savingsPercent()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ChromaColors.SurfaceCard)
                        .border(1.dp, ChromaColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ChromaColors.SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = ChromaColors.CyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = ChromaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sizeLine = if (entry.originalSizeBytes > 0L) {
                                "${ExportConfig.formatBytes(entry.originalSizeBytes)} → ${ExportConfig.formatBytes(entry.outputSizeBytes)}"
                            } else {
                                ExportConfig.formatBytes(entry.outputSizeBytes)
                            }
                            Text(
                                text = "$sizeLine • ${entry.resolutionLabel} ${entry.formatLabel}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ChromaColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (savedPct != 0) {
                            StudioBadge(
                                text = if (savedPct > 0) "-$savedPct%" else "+${abs(savedPct)}%",
                                accent = if (savedPct > 0) ChromaColors.EmeraldAccent else ChromaColors.AmberAccent
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onOpenEntry(uri, entry.mimeType) }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.action_open_gallery))
                        }
                        TextButton(onClick = { onShareEntry(uri, entry.mimeType) }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.action_share))
                        }
                        IconButton(onClick = { onDeleteEntry(entry.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = ChromaColors.RoseAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
