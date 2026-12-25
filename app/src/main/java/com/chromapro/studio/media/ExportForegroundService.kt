package com.chromapro.studio.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.chromapro.studio.MainActivity
import com.chromapro.studio.R
import com.chromapro.studio.image.ImageOptimizerEngine
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.ImageOptimizeConfig
import com.chromapro.studio.model.SelectedImageItem
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoMetadata
import com.chromapro.studio.model.VideoTrimRange
import com.chromapro.studio.security.ExportHistoryEntry
import com.chromapro.studio.security.ExportHistoryStore
import com.chromapro.studio.security.ExportMediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.roundToInt

enum class QueueItemStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class ExportQueueItemState(
    val id: String,
    val title: String,
    val mediaType: ExportMediaType,
    val status: QueueItemStatus = QueueItemStatus.QUEUED,
    val progressPercent: Int = 0,
    val originalSizeBytes: Long = 0L,
    val outputSizeBytes: Long = 0L,
    val savedUri: Uri? = null,
    val outputFileName: String? = null,
    val mimeType: String = "video/mp4",
    val presetLabel: String = "",
    val errorMessage: String? = null,
    val technicalDetails: String? = null
)

data class ExportQueueSnapshot(
    val items: List<ExportQueueItemState> = emptyList(),
    val isRunning: Boolean = false
) {
    val totalCount: Int get() = items.size
    val completedCount: Int get() = items.count { it.status == QueueItemStatus.COMPLETED }
    val failedCount: Int get() = items.count { it.status == QueueItemStatus.FAILED }
    val overallProgressPercent: Int
        get() {
            if (items.isEmpty()) return 0
            val sum = items.sumOf {
                when (it.status) {
                    QueueItemStatus.COMPLETED -> 100
                    QueueItemStatus.RUNNING -> it.progressPercent.coerceIn(0, 99)
                    else -> 0
                }
            }
            return (sum.toFloat() / items.size.toFloat()).roundToInt().coerceIn(0, 100)
        }
}

sealed interface QueuedExportJob {
    val id: String
    val title: String
    val mediaType: ExportMediaType
    val originalSizeBytes: Long

    data class VideoJob(
        override val id: String = UUID.randomUUID().toString(),
        val sourceUri: Uri,
        val metadata: VideoMetadata,
        val gradingParams: ColorGradingParams,
        val lutPreset: CinematicLutPreset,
        val lutIntensity: Float,
        val aspectRatio: AspectRatioOption,
        val trimRange: VideoTrimRange,
        val audioMode: VideoAudioMode,
        val exportConfig: ExportConfig
    ) : QueuedExportJob {
        override val title: String = metadata.displayName
        override val mediaType: ExportMediaType =
            if (audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) ExportMediaType.AUDIO else ExportMediaType.VIDEO
        override val originalSizeBytes: Long = metadata.fileSizeBytes
    }

    data class ImageJob(
        override val id: String = UUID.randomUUID().toString(),
        val item: SelectedImageItem,
        val config: ImageOptimizeConfig
    ) : QueuedExportJob {
        override val title: String = item.displayName
        override val mediaType: ExportMediaType = ExportMediaType.IMAGE
        override val originalSizeBytes: Long = item.originalSizeBytes
    }
}

/**
 * Shared sequential export queue coordinator bridging ExportForegroundService,
 * direct Dispatchers.Main fallback, ExportHistoryStore, and StudioViewModel.
 */
object ExportCoordinator {
    private val _videoExportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val state: StateFlow<ExportUiState> = _videoExportState.asStateFlow()

    private val _queueSnapshot = MutableStateFlow(ExportQueueSnapshot())
    val queueSnapshot: StateFlow<ExportQueueSnapshot> = _queueSnapshot.asStateFlow()

    private val _historyVersion = MutableStateFlow(0L)
    val historyVersion: StateFlow<Long> = _historyVersion.asStateFlow()

    internal val pendingJobs = ConcurrentLinkedQueue<QueuedExportJob>()
    private val directFallbackRef = AtomicReference<(() -> Unit)?>(null)
    private val workerRunning = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun enqueueAndStart(
        context: Context,
        jobs: List<QueuedExportJob>,
        onDirectMainFallback: () -> Unit
    ) {
        if (jobs.isEmpty()) return
        directFallbackRef.set(onDirectMainFallback)

        // Reset old finished queue items when starting a fresh run
        if (!workerRunning.get()) {
            _queueSnapshot.value = ExportQueueSnapshot(items = emptyList(), isRunning = true)
        }

        val newStates = jobs.map { job ->
            pendingJobs.add(job)
            ExportQueueItemState(
                id = job.id,
                title = job.title,
                mediaType = job.mediaType,
                status = QueueItemStatus.QUEUED,
                originalSizeBytes = job.originalSizeBytes,
                mimeType = when (job) {
                    is QueuedExportJob.VideoJob ->
                        if (job.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) "audio/mp4" else "video/mp4"
                    is QueuedExportJob.ImageJob -> job.config.format.mimeType
                },
                presetLabel = when (job) {
                    is QueuedExportJob.VideoJob ->
                        if (job.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) {
                            "AAC M4A"
                        } else {
                            val tag = when (job.exportConfig.presetId) {
                                com.chromapro.studio.model.ExportPresetId.MASTER_PRO -> "Master"
                                com.chromapro.studio.model.ExportPresetId.TIKTOK_REELS -> "TikTok / Reels"
                                com.chromapro.studio.model.ExportPresetId.YOUTUBE_HD -> "YouTube HD"
                                com.chromapro.studio.model.ExportPresetId.WHATSAPP_SMART -> "WhatsApp"
                                com.chromapro.studio.model.ExportPresetId.CUSTOM -> "Custom"
                            }
                            "$tag • ${job.exportConfig.resolution.label}"
                        }
                    is QueuedExportJob.ImageJob -> job.config.format.label
                }
            )
        }

        _queueSnapshot.update { snap ->
            snap.copy(items = snap.items + newStates, isRunning = true)
        }

        if (jobs.any { it is QueuedExportJob.VideoJob }) {
            _videoExportState.value = ExportUiState.Running(0)
        }

        if (workerRunning.get()) return

        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_START_QUEUE
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Throwable) {
            // Android 14–17 / ColorOS restricted FGS: immediately run directly on Dispatchers.Main
            triggerDirectFallback()
        }
    }

    internal fun triggerDirectFallback() {
        val cb = directFallbackRef.getAndSet(null)
        if (cb != null) {
            mainHandler.post { cb() }
        }
    }

    internal fun tryClaimWorker(): Boolean = workerRunning.compareAndSet(false, true)

    internal fun releaseWorker() {
        workerRunning.set(false)
        _queueSnapshot.update { it.copy(isRunning = false) }
    }

    internal fun updateItem(id: String, transform: (ExportQueueItemState) -> ExportQueueItemState) {
        _queueSnapshot.update { snap ->
            snap.copy(items = snap.items.map { if (it.id == id) transform(it) else it })
        }
    }

    internal fun updateVideoExportState(newState: ExportUiState) {
        _videoExportState.value = newState
    }

    internal fun notifyHistoryUpdated() {
        _historyVersion.update { it + 1L }
    }

    /**
     * Safely dequeues a pending (QUEUED) job without interrupting the currently active export.
     */
    fun removePendingItem(id: String): Boolean {
        val removed = pendingJobs.removeIf { it.id == id }
        if (removed) {
            _queueSnapshot.update { snap ->
                snap.copy(
                    items = snap.items.map { item ->
                        if (item.id == id && item.status == QueueItemStatus.QUEUED) {
                            item.copy(status = QueueItemStatus.CANCELLED)
                        } else {
                            item
                        }
                    }
                )
            }
        }
        return removed
    }

    fun cancelAll(context: Context) {
        pendingJobs.clear()
        directFallbackRef.set(null)
        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_CANCEL_QUEUE
        }
        runCatching { context.startService(intent) }
        _queueSnapshot.update { snap ->
            snap.copy(
                isRunning = false,
                items = snap.items.map { item ->
                    if (item.status == QueueItemStatus.QUEUED || item.status == QueueItemStatus.RUNNING) {
                        item.copy(status = QueueItemStatus.CANCELLED)
                    } else {
                        item
                    }
                }
            )
        }
        _videoExportState.value = ExportUiState.Idle
    }

    fun resetVideoStateToIdle() {
        _videoExportState.value = ExportUiState.Idle
    }

    fun clearFinishedQueueItems() {
        if (workerRunning.get()) return
        _queueSnapshot.value = ExportQueueSnapshot()
    }
}

/**
 * Shared sequential runner executed inside ExportForegroundService (or direct Main fallback).
 * Strictly runs Media3 Transformer on Dispatchers.Main and ImageOptimizerEngine on Dispatchers.Default.
 */
class SequentialQueueRunner(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onProgressNotify: (overallPercent: Int, label: String) -> Unit,
    private val onAllFinished: () -> Unit
) {
    private val videoExportManager = VideoExportManager(context)
    private val imageOptimizerEngine = ImageOptimizerEngine(context)
    private val historyStore = ExportHistoryStore(context)
    private var activeJob: Job? = null

    fun startIfIdle() {
        if (!ExportCoordinator.tryClaimWorker()) return
        activeJob = scope.launch(Dispatchers.Main) {
            try {
                while (true) {
                    val next = ExportCoordinator.pendingJobs.poll() ?: break
                    processSingleJob(next)
                }
            } catch (_: CancellationException) {
                videoExportManager.cancel()
            } finally {
                ExportCoordinator.releaseWorker()
                onAllFinished()
            }
        }
    }

    fun cancel() {
        ExportCoordinator.pendingJobs.clear()
        videoExportManager.cancel()
        activeJob?.cancel()
        activeJob = null
        ExportCoordinator.releaseWorker()
    }

    private suspend fun processSingleJob(job: QueuedExportJob) {
        ExportCoordinator.updateItem(job.id) {
            it.copy(status = QueueItemStatus.RUNNING, progressPercent = 0)
        }
        val snapBefore = ExportCoordinator.queueSnapshot.value
        onProgressNotify(snapBefore.overallProgressPercent, job.title)

        when (job) {
            is QueuedExportJob.VideoJob -> runVideoJob(job)
            is QueuedExportJob.ImageJob -> runImageJob(job)
        }
    }

    private suspend fun runVideoJob(job: QueuedExportJob.VideoJob) {
        ExportCoordinator.updateVideoExportState(ExportUiState.Running(0))
        val outcome = suspendCancellableCoroutine<Result<SavedMediaResult>> { cont ->
            cont.invokeOnCancellation { videoExportManager.cancel() }
            videoExportManager.startExport(
                scope = scope,
                sourceUri = job.sourceUri,
                metadata = job.metadata,
                gradingParams = job.gradingParams,
                lutPreset = job.lutPreset,
                lutIntensity = job.lutIntensity,
                aspectRatio = job.aspectRatio,
                trimRange = job.trimRange,
                audioMode = job.audioMode,
                exportConfig = job.exportConfig,
                onProgress = { pct ->
                    ExportCoordinator.updateItem(job.id) { it.copy(progressPercent = pct) }
                    ExportCoordinator.updateVideoExportState(ExportUiState.Running(pct))
                    onProgressNotify(ExportCoordinator.queueSnapshot.value.overallProgressPercent, job.title)
                },
                onSaving = {
                    ExportCoordinator.updateVideoExportState(ExportUiState.SavingToGallery)
                },
                onCompleted = { saved ->
                    if (cont.isActive) cont.resume(Result.success(saved))
                },
                onError = { userMsg, details ->
                    if (cont.isActive) cont.resume(Result.failure(ExportFailureException(userMsg, details)))
                }
            )
        }

        outcome.onSuccess { saved ->
            val dims = job.exportConfig.resolveTargetDimensions(
                job.metadata.displayWidth,
                job.metadata.displayHeight,
                job.aspectRatio
            )
            val resLabel = if (job.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) {
                "AAC M4A"
            } else {
                "${dims?.first ?: job.metadata.displayWidth}x${dims?.second ?: job.metadata.displayHeight}"
            }
            historyStore.addEntry(
                ExportHistoryEntry(
                    uriString = saved.uri.toString(),
                    displayName = saved.displayName,
                    mediaType = job.mediaType,
                    mimeType = saved.mimeType,
                    originalSizeBytes = job.originalSizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    resolutionLabel = resLabel,
                    formatLabel = if (job.audioMode == VideoAudioMode.EXTRACT_AUDIO_ONLY) "M4A" else job.exportConfig.codec.label
                )
            )
            ExportCoordinator.notifyHistoryUpdated()
            ExportCoordinator.updateItem(job.id) {
                it.copy(
                    status = QueueItemStatus.COMPLETED,
                    progressPercent = 100,
                    outputSizeBytes = saved.sizeBytes,
                    savedUri = saved.uri,
                    outputFileName = saved.displayName,
                    mimeType = saved.mimeType
                )
            }
            ExportCoordinator.updateVideoExportState(
                ExportUiState.Completed(
                    savedUri = saved.uri,
                    fileName = saved.displayName,
                    fileSizeBytes = saved.sizeBytes,
                    mimeType = saved.mimeType
                )
            )
        }.onFailure { err ->
            val failure = err as? ExportFailureException
            val msg = failure?.userMessage ?: err.localizedMessage ?: "Export failed"
            val details = failure?.technicalDetails ?: msg
            ExportCoordinator.updateItem(job.id) {
                it.copy(
                    status = QueueItemStatus.FAILED,
                    errorMessage = msg,
                    technicalDetails = details
                )
            }
            ExportCoordinator.updateVideoExportState(ExportUiState.Failed(msg, details))
        }
    }

    private suspend fun runImageJob(job: QueuedExportJob.ImageJob) {
        try {
            ExportCoordinator.updateItem(job.id) { it.copy(progressPercent = 25) }
            onProgressNotify(ExportCoordinator.queueSnapshot.value.overallProgressPercent, job.title)

            val outcome = imageOptimizerEngine.optimizeAndSave(job.item, job.config)

            historyStore.addEntry(
                ExportHistoryEntry(
                    uriString = outcome.savedUri.toString(),
                    displayName = outcome.displayName,
                    mediaType = ExportMediaType.IMAGE,
                    mimeType = outcome.actualFormat.mimeType,
                    originalSizeBytes = outcome.originalSizeBytes,
                    outputSizeBytes = outcome.outputSizeBytes,
                    resolutionLabel = "${outcome.outputWidth}x${outcome.outputHeight}",
                    formatLabel = outcome.actualFormat.label
                )
            )
            ExportCoordinator.notifyHistoryUpdated()

            ExportCoordinator.updateItem(job.id) {
                it.copy(
                    status = QueueItemStatus.COMPLETED,
                    progressPercent = 100,
                    outputSizeBytes = outcome.outputSizeBytes,
                    savedUri = outcome.savedUri,
                    outputFileName = outcome.displayName,
                    mimeType = outcome.actualFormat.mimeType
                )
            }
            onProgressNotify(ExportCoordinator.queueSnapshot.value.overallProgressPercent, job.title)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ExportCoordinator.updateItem(job.id) {
                it.copy(
                    status = QueueItemStatus.FAILED,
                    errorMessage = t.localizedMessage ?: "Image optimization failed",
                    technicalDetails = "${t.javaClass.name}: ${t.message}"
                )
            }
        }
    }

    private class ExportFailureException(
        val userMessage: String,
        val technicalDetails: String
    ) : Exception(userMessage)
}

/**
 * Android 14–17 / ColorOS-safe Foreground Service executing the sequential Video + Image Export Queue.
 */
class ExportForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var notificationManager: NotificationManager
    private lateinit var queueRunner: SequentialQueueRunner
    private var lastNotifiedPercent: Int = -1

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
        queueRunner = SequentialQueueRunner(
            context = applicationContext,
            scope = serviceScope,
            onProgressNotify = { overallPct, label ->
                if (overallPct != lastNotifiedPercent && (overallPct % 2 == 0 || overallPct >= 99)) {
                    lastNotifiedPercent = overallPct
                    runCatching {
                        notificationManager.notify(
                            NOTIFICATION_ID,
                            buildProgressNotification(overallPct, label, indeterminate = false)
                        )
                    }
                }
            },
            onAllFinished = { finishService() }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_QUEUE -> {
                queueRunner.cancel()
                ExportCoordinator.updateVideoExportState(ExportUiState.Idle)
                finishService()
                return START_NOT_STICKY
            }
            ACTION_START_QUEUE -> {
                ensureNotificationChannel()
                val fgStarted = tryStartForegroundSafe(
                    buildProgressNotification(0, getString(R.string.app_name), indeterminate = true)
                )
                if (!fgStarted) {
                    stopSelf()
                    ExportCoordinator.triggerDirectFallback()
                    return START_NOT_STICKY
                }
                lastNotifiedPercent = -1
                queueRunner.startIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun tryStartForegroundSafe(notification: Notification): Boolean {
        return try {
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun finishService() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        runCatching {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.export_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.export_notif_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(
        progress: Int,
        itemLabel: String,
        indeterminate: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ExportForegroundService::class.java).apply {
                action = ACTION_CANCEL_QUEUE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val snap = ExportCoordinator.queueSnapshot.value
        val contentText = if (snap.totalCount > 1) {
            "${snap.completedCount}/${snap.totalCount} • $progress% • $itemLabel"
        } else {
            getString(R.string.export_in_progress, progress)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_export)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_cancel), cancelIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        queueRunner.cancel()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START_QUEUE = "com.chromapro.studio.action.START_QUEUE"
        const val ACTION_CANCEL_QUEUE = "com.chromapro.studio.action.CANCEL_QUEUE"
        private const val CHANNEL_ID = "h_converter_export_channel"
        private const val NOTIFICATION_ID = 4401
    }
}
