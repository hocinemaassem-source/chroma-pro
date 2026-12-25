package com.chromapro.studio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.ui.screens.StudioScreen
import com.chromapro.studio.ui.theme.ChromaProTheme
import com.chromapro.studio.ui.viewmodel.StudioViewModel
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: StudioViewModel by viewModels()

    private val openVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    private val pickImagesLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.onImagesSelected(uris)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Export runs cleanly even if notifications are denied */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val layoutDirection = when (uiState.appLanguage) {
                AppLanguage.ARABIC -> LayoutDirection.Rtl
                AppLanguage.ENGLISH -> LayoutDirection.Ltr
                AppLanguage.SYSTEM -> {
                    val isRtl = Locale.getDefault().language.equals("ar", ignoreCase = true)
                    if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                ChromaProTheme {
                    StudioScreen(
                        state = uiState,
                        player = viewModel.player,
                        onSelectHomeTab = viewModel::selectHomeTab,
                        onOpenQueueSheet = viewModel::openQueueSheet,
                        onDismissQueueSheet = viewModel::dismissQueueSheet,
                        onRemovePendingQueueItem = viewModel::removePendingQueueItem,
                        onConsumeQueueSnackbar = viewModel::consumeQueueSnackbar,
                        onExitVideoEditor = viewModel::exitVideoEditor,
                        onExitPhotoEditor = viewModel::exitPhotoEditor,
                        onPickVideo = { openVideoLauncher.launch(arrayOf("video/*")) },
                        onPickImages = {
                            pickImagesLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onSelectTab = viewModel::selectTab,
                        onRunAiGrade = { viewModel.runHybridAutoGrade(forceOffline = false) },
                        onRunOfflineGrade = { viewModel.runHybridAutoGrade(forceOffline = true) },
                        onUpdateParams = viewModel::updateGradingParams,
                        onSelectLut = viewModel::selectLutPreset,
                        onLutIntensityChange = viewModel::updateLutIntensity,
                        onUpdateTrimRange = viewModel::updateTrimRange,
                        onApplyTrimFinished = viewModel::applyTrimToPreview,
                        onSelectAudioMode = viewModel::selectAudioMode,
                        onSelectAspectRatio = viewModel::selectAspectRatio,
                        onSaveCustomPreset = viewModel::saveCustomPreset,
                        onApplyCustomPreset = viewModel::applyCustomPreset,
                        onDeleteCustomPreset = viewModel::deleteCustomPreset,
                        onResetGrading = viewModel::resetGrading,
                        onToggleCompare = viewModel::toggleCompareSplit,
                        onSplitPositionChange = viewModel::updateSplitPosition,
                        onHoldOriginalChange = viewModel::setHoldOriginal,
                        onToggleMute = viewModel::toggleMute,
                        onToggleHistogramOverlay = viewModel::toggleLiveHistogramOverlay,
                        onExtractFrameToImage = viewModel::extractCurrentFrameToImageStudio,
                        onOpenExport = {
                            requestNotificationPermissionIfNeeded()
                            viewModel.openExportSheet()
                        },
                        onEnterExportPreview = viewModel::enterExportPreviewMode,
                        onExitExportPreview = viewModel::exitExportPreviewMode,
                        onDismissExport = viewModel::dismissExportSheet,
                        onDismissExportErrorDialog = viewModel::dismissExportErrorDialog,
                        onSelectExportPreset = viewModel::selectExportPreset,
                        onUpdateCustomExport = viewModel::updateCustomExport,
                        onStartExport = { queueOnly -> viewModel.startHardwareExport(addToQueueOnly = queueOnly) },
                        onCancelExport = viewModel::cancelExport,
                        onSelectActiveImageIndex = viewModel::selectActiveImageIndex,
                        onUpdateImageConfig = viewModel::updateImageConfig,
                        onImageSplitPositionChange = viewModel::updateImageSplitPosition,
                        onRunAiPhotoAutoTune = { viewModel.runAiPhotoAutoTune(forceOffline = false) },
                        onResetImageEnhancements = viewModel::resetImageEnhancements,
                        onStartImageOptimizeQueue = {
                            requestNotificationPermissionIfNeeded()
                            viewModel.startImageOptimizationQueue()
                        },
                        onClearFinishedQueue = viewModel::clearFinishedQueue,
                        onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                        onClearHistory = viewModel::clearHistory,
                        onShareMedia = ::shareMediaUri,
                        onShareMultipleImages = ::shareMultipleImageUris,
                        onOpenMedia = ::openMediaUri,
                        onOpenSettings = viewModel::openSettings,
                        onDismissSettings = viewModel::dismissSettings,
                        onSaveApiKey = viewModel::saveApiKey,
                        onSaveModelId = viewModel::saveGeminiModelId,
                        onClearApiKey = viewModel::clearApiKey,
                        onTestApiKey = viewModel::testApiKey,
                        onSelectLanguage = { lang ->
                            viewModel.setAppLanguage(lang)
                            applyLocale(lang)
                        },
                        onDismissError = viewModel::clearErrorBanner,
                        onClearLastCrashLog = viewModel::clearLastCrashLog
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.player.pause()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun applyLocale(language: AppLanguage) {
        val locales = if (language.tag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    private fun shareMediaUri(uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.action_share)))
    }

    private fun shareMultipleImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            shareMediaUri(uris.first(), "image/*")
            return
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.action_share_all)))
    }

    private fun openMediaUri(uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(intent) }
    }
}
