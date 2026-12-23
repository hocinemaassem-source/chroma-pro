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
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportConfig
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.VideoMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicReference

data class ExportJobRequest(
    val sourceUri: Uri,
    val metadata: VideoMetadata,
    val gradingParams: ColorGradingParams,
    val lutPreset: CinematicLutPreset,
    val lutIntensity: Float,
    val aspectRatio: AspectRatioOption,
    val exportConfig: ExportConfig
)

/**
 * Shared coordinator bridging ExportForegroundService and StudioViewModel.
 *
 * Includes automatic direct-fallback execution on Dispatchers.Main whenever Android 14–17 / ColorOS
 * blocks Foreground Service startup (SecurityException / ForegroundServiceStartNotAllowedException).
 */
object ExportCoordinator {
    private val _state = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val state: StateFlow<ExportUiState> = _state.asStateFlow()

    internal val pendingRequest = AtomicReference<ExportJobRequest?>(null)
    private val fallbackCallbackRef = AtomicReference<((ExportJobRequest) -> Unit)?>(null)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun start(
        context: Context,
        request: ExportJobRequest,
        onDirectMainFallback: (ExportJobRequest) -> Unit
    ) {
        pendingRequest.set(request)
        fallbackCallbackRef.set(onDirectMainFallback)
        _state.value = ExportUiState.Running(0)

        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_START_EXPORT
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Throwable) {
            // SecurityException / ForegroundServiceStartNotAllowedException / OEM restriction:
            // Never crash — immediately fall back to running Media3 Transformer on Dispatchers.Main
            triggerDirectFallback(request)
        }
    }

    internal fun triggerDirectFallback(request: ExportJobRequest) {
        pendingRequest.set(null)
        val callback = fallbackCallbackRef.getAndSet(null)
        if (callback != null) {
            mainHandler.post { callback(request) }
        }
    }

    fun cancel(context: Context) {
        pendingRequest.set(null)
        fallbackCallbackRef.set(null)
        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_CANCEL_EXPORT
        }
        runCatching { context.startService(intent) }
        _state.value = ExportUiState.Idle
    }

    fun resetToIdle() {
        pendingRequest.set(null)
        fallbackCallbackRef.set(null)
        _state.value = ExportUiState.Idle
    }

    internal fun updateState(newState: ExportUiState) {
        if (newState is ExportUiState.Completed || newState is ExportUiState.Failed || newState is ExportUiState.Idle) {
            fallbackCallbackRef.set(null)
        }
        _state.value = newState
    }
}

/**
 * Android 14–17 / ColorOS-safe Foreground Service for Media3 hardware exports.
 *
 * - Always creates NotificationChannel BEFORE calling ServiceCompat.startForeground
 * - Uses dedicated monochrome vector icon (R.drawable.ic_stat_export), never adaptive mipmap
 * - Wraps ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC) in try/catch
 *   and falls back seamlessly to direct Main-thread export if restricted by the OS
 */
class ExportForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var exportManager: VideoExportManager
    private lateinit var notificationManager: NotificationManager
    private var lastNotifiedPercent: Int = -1

    override fun onCreate() {
        super.onCreate()
        exportManager = VideoExportManager(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_EXPORT -> {
                exportManager.cancel()
                ExportCoordinator.updateState(ExportUiState.Idle)
                finishService()
                return START_NOT_STICKY
            }
            ACTION_START_EXPORT -> {
                val request = ExportCoordinator.pendingRequest.getAndSet(null)
                if (request == null) {
                    finishService()
                    return START_NOT_STICKY
                }

                // Step 1: Always guarantee channel exists before building/posting notification
                ensureNotificationChannel()

                // Step 2: Promote to Foreground inside try/catch with explicit DATA_SYNC type
                val foregroundStarted = tryStartForegroundSafe(
                    buildProgressNotification(progress = 0, indeterminate = true)
                )
                if (!foregroundStarted) {
                    // Android 14–17 / ColorOS blocked FGS: seamlessly hand back to ViewModel Main thread
                    stopSelf()
                    ExportCoordinator.triggerDirectFallback(request)
                    return START_NOT_STICKY
                }

                lastNotifiedPercent = -1
                exportManager.startExport(
                    scope = serviceScope,
                    sourceUri = request.sourceUri,
                    metadata = request.metadata,
                    gradingParams = request.gradingParams,
                    lutPreset = request.lutPreset,
                    lutIntensity = request.lutIntensity,
                    aspectRatio = request.aspectRatio,
                    exportConfig = request.exportConfig,
                    onProgress = { pct ->
                        ExportCoordinator.updateState(ExportUiState.Running(pct))
                        if (pct != lastNotifiedPercent && (pct % 2 == 0 || pct >= 99)) {
                            lastNotifiedPercent = pct
                            runCatching {
                                notificationManager.notify(
                                    NOTIFICATION_ID,
                                    buildProgressNotification(progress = pct, indeterminate = false)
                                )
                            }
                        }
                    },
                    onSaving = {
                        ExportCoordinator.updateState(ExportUiState.SavingToGallery)
                        runCatching {
                            notificationManager.notify(
                                NOTIFICATION_ID,
                                buildSavingNotification()
                            )
                        }
                    },
                    onCompleted = { saved ->
                        ExportCoordinator.updateState(
                            ExportUiState.Completed(
                                savedUri = saved.uri,
                                fileName = saved.displayName,
                                fileSizeBytes = saved.sizeBytes
                            )
                        )
                        finishService()
                    },
                    onError = { userMsg, details ->
                        ExportCoordinator.updateState(
                            ExportUiState.Failed(
                                message = userMsg,
                                technicalDetails = details
                            )
                        )
                        finishService()
                    }
                )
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
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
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

    private fun buildProgressNotification(progress: Int, indeterminate: Boolean): Notification {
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
                action = ACTION_CANCEL_EXPORT
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_export)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.export_in_progress, progress))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_cancel), cancelIntent)
            .build()
    }

    private fun buildSavingNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_export)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.export_saving))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        exportManager.cancel()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START_EXPORT = "com.chromapro.studio.action.START_EXPORT"
        const val ACTION_CANCEL_EXPORT = "com.chromapro.studio.action.CANCEL_EXPORT"
        private const val CHANNEL_ID = "chroma_pro_export_channel"
        private const val NOTIFICATION_ID = 4401
    }
}
