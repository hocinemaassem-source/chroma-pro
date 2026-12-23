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
import android.os.IBinder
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
 * Shared coordinator bridging ExportForegroundService progress and StudioViewModel.
 */
object ExportCoordinator {
    private val _state = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val state: StateFlow<ExportUiState> = _state.asStateFlow()

    internal val pendingRequest = AtomicReference<ExportJobRequest?>(null)

    fun start(context: Context, request: ExportJobRequest) {
        pendingRequest.set(request)
        _state.value = ExportUiState.Running(0)
        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_START_EXPORT
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (t: Throwable) {
            pendingRequest.set(null)
            _state.value = ExportUiState.Failed(
                message = t.localizedMessage ?: "Could not start export service",
                technicalDetails = "${t.javaClass.simpleName}: ${t.message}"
            )
        }
    }

    fun cancel(context: Context) {
        val intent = Intent(context, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_CANCEL_EXPORT
        }
        runCatching { context.startService(intent) }
        _state.value = ExportUiState.Idle
    }

    fun resetToIdle() {
        _state.value = ExportUiState.Idle
    }

    internal fun updateState(newState: ExportUiState) {
        _state.value = newState
    }
}

/**
 * Foreground Service keeping long Media3 hardware exports alive across ColorOS / Android OEM
 * background killers with a persistent progress notification and cancel action.
 */
class ExportForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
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
                // Must promote to foreground immediately to prevent Android 12+ timeout crash
                promoteToForeground(buildProgressNotification(progress = 0, indeterminate = true))

                val request = ExportCoordinator.pendingRequest.getAndSet(null)
                if (request == null) {
                    ExportCoordinator.updateState(
                        ExportUiState.Failed(
                            message = "Missing export parameters",
                            technicalDetails = "ExportForegroundService received null ExportJobRequest."
                        )
                    )
                    finishService()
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
                            notificationManager.notify(
                                NOTIFICATION_ID,
                                buildProgressNotification(progress = pct, indeterminate = false)
                            )
                        }
                    },
                    onSaving = {
                        ExportCoordinator.updateState(ExportUiState.SavingToGallery)
                        notificationManager.notify(
                            NOTIFICATION_ID,
                            buildSavingNotification()
                        )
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

    private fun promoteToForeground(notification: Notification) {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (_: Throwable) {
            // Fallback without type on older or restricted builds
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun finishService() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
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
            .setSmallIcon(R.mipmap.ic_launcher)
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
            .setSmallIcon(R.mipmap.ic_launcher)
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
