package com.chromapro.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.chromapro.studio.R
import com.chromapro.studio.media.QueueItemStatus
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.model.AspectRatioOption
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExportPresetId
import com.chromapro.studio.model.ExportUiState
import com.chromapro.studio.model.HomeTab
import com.chromapro.studio.model.ImageOptimizeConfig
import com.chromapro.studio.model.LiveLumaEstimator
import com.chromapro.studio.model.StudioTab
import com.chromapro.studio.model.StudioUiState
import com.chromapro.studio.model.TargetResolution
import com.chromapro.studio.model.VideoAudioMode
import com.chromapro.studio.model.VideoCodec
import com.chromapro.studio.security.CustomUserPreset
import com.chromapro.studio.security.PresetKind
import com.chromapro.studio.ui.components.ExportBottomSheet
import com.chromapro.studio.ui.components.ExportQueueBottomSheet
import com.chromapro.studio.ui.components.GradingControlsPanel
import com.chromapro.studio.ui.components.HistoryTab
import com.chromapro.studio.ui.components.ImageStudioTab
import com.chromapro.studio.ui.components.LtrText
import com.chromapro.studio.ui.components.QuickRecentExportsStrip
import com.chromapro.studio.ui.components.SettingsDialog
import com.chromapro.studio.ui.components.StreamSpecsDialog
import com.chromapro.studio.ui.components.StudioBrandEmblem
import com.chromapro.studio.ui.components.StudioEmptyStateCard
import com.chromapro.studio.ui.components.StudioErrorBanner
import com.chromapro.studio.ui.components.StudioLoadingCard
import com.chromapro.studio.ui.components.StudioPrivacyBadge
import com.chromapro.studio.ui.components.StudioSnackbarHost
import com.chromapro.studio.ui.components.VideoPreviewViewport
import com.chromapro.studio.ui.theme.StudioColors
import com.chromapro.studio.ui.theme.StudioTextStyles
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    state: StudioUiState,
    player: ExoPlayer,
    onSelectHomeTab: (HomeTab) -> Unit,
    onOpenQueueSheet: () -> Unit,
    onDismissQueueSheet: () -> Unit,
    onRemovePendingQueueItem: (String) -> Unit,
    onConsumeQueueSnackbar: () -> Unit,
    onExitVideoEditor: () -> Unit,
    onExitPhotoEditor: () -> Unit,
    onPickVideo: () -> Unit,
    onPickImages: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onRunAiGrade: () -> Unit,
    onRunOfflineGrade: () -> Unit,
    onUpdateParams: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onSelectLut: (CinematicLutPreset) -> Unit,
    onLutIntensityChange: (Float) -> Unit,
    onUpdateTrimRange: (Long, Long) -> Unit,
    onApplyTrimFinished: () -> Unit,
    onSelectAudioMode: (VideoAudioMode) -> Unit,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    onSaveCustomPreset: (String, PresetKind) -> Unit,
    onApplyCustomPreset: (CustomUserPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onResetGrading: () -> Unit,
    onToggleCompare: () -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldOriginalChange: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onToggleHistogramOverlay: () -> Unit,
    onExtractFrameToImage: () -> Unit,
    onOpenExport: () -> Unit,
    onEnterExportPreview: () -> Unit,
    onExitExportPreview: (Boolean) -> Unit,
    onDismissExport: () -> Unit,
    onDismissExportErrorDialog: () -> Unit,
    onSelectExportPreset: (ExportPresetId) -> Unit,
    onUpdateCustomExport: (TargetResolution?, Float?, VideoCodec?) -> Unit,
    onStartExport: (Boolean) -> Unit,
    onCancelExport: () -> Unit,
    // Image studio callbacks
    onSelectActiveImageIndex: (Int) -> Unit,
    onUpdateImageConfig: ((ImageOptimizeConfig) -> ImageOptimizeConfig) -> Unit,
    onImageSplitPositionChange: (Float) -> Unit,
    onRunAiPhotoAutoTune: () -> Unit,
    onResetImageEnhancements: () -> Unit,
    onStartImageOptimizeQueue: () -> Unit,
    // History & Share callbacks
    onClearFinishedQueue: () -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onShareMedia: (Uri, String) -> Unit,
    onShareMultipleImages: (List<Uri>) -> Unit,
    onOpenMedia: (Uri, String) -> Unit,
    // Settings & Errors
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSaveApiKey: (String) -> Boolean,
    onSaveModelId: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestApiKey: (String, String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismissError: () -> Unit,
    onClearLastCrashLog: () -> Unit
) {
    val isInVideoEditor = state.homeTab == HomeTab.VIDEO && state.selectedVideoUri != null
    val isInPhotoEditor = state.homeTab == HomeTab.IMAGES && state.imageStudio.selectedImages.isNotEmpty()
    val showBottomBar = !isInVideoEditor && !isInPhotoEditor && !state.showSettingsDialog

    var showStreamSpecsDialog by remember { mutableStateOf(false) }

    val activeQueueCount = remember(state.queueSnapshot) {
        state.queueSnapshot.items.count {
            it.status == QueueItemStatus.QUEUED || it.status == QueueItemStatus.RUNNING
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val exportDoneLabel = stringResource(R.string.export_complete)
    val viewQueueActionLabel = stringResource(R.string.action_view_queue)

    LaunchedEffect(state.queueSnackbarMessage) {
        val msg = state.queueSnackbarMessage
        if (!msg.isNullOrBlank()) {
            onConsumeQueueSnackbar()
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = viewQueueActionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onOpenQueueSheet()
            }
        }
    }

    LaunchedEffect(state.exportState) {
        val completed = state.exportState as? ExportUiState.Completed
        if (completed != null && !state.showExportSheet) {
            snackbarHostState.showSnackbar(
                message = "$exportDoneLabel • ${completed.fileName}",
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(state.imageStudio.statusBanner) {
        val banner = state.imageStudio.statusBanner
        if (!banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = banner,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Hardware & Predictive Back handling across overlays, sheets, editors, and tabs
    val interceptBack = showStreamSpecsDialog ||
        state.showQueueSheet ||
        state.isExportPreviewMode ||
        state.showExportSheet ||
        state.showSettingsDialog ||
        isInVideoEditor ||
        isInPhotoEditor ||
        state.homeTab != HomeTab.VIDEO

    BackHandler(enabled = interceptBack) {
        when {
            showStreamSpecsDialog -> showStreamSpecsDialog = false
            state.showQueueSheet -> onDismissQueueSheet()
            state.isExportPreviewMode -> onExitExportPreview(false)
            state.showExportSheet -> onDismissExport()
            state.showSettingsDialog -> onDismissSettings()
            isInVideoEditor -> onExitVideoEditor()
            isInPhotoEditor -> onExitPhotoEditor()
            state.homeTab != HomeTab.VIDEO -> onSelectHomeTab(HomeTab.VIDEO)
        }
    }

    val liveLumaReading = remember(
        state.analysisResult,
        state.gradingParams,
        state.lutPreset,
        state.lutIntensity
    ) {
        state.analysisResult?.let { analysis ->
            LiveLumaEstimator.estimate(
                baseMeanLuma = analysis.histogramStats.meanLuma,
                baseP95 = analysis.histogramStats.lumaP95,
                params = state.gradingParams,
                lutPreset = state.lutPreset,
                lutIntensity = state.lutIntensity
            )
        }
    }

    val customImagePresets = remember(state.customPresets) {
        state.customPresets.filter { it.kind == PresetKind.IMAGE }
    }

    val streamSummaryPill = remember(state.analysisResult) {
        state.analysisResult?.metadata?.let { meta ->
            val shortEdge = min(meta.displayWidth, meta.displayHeight)
            val fps = meta.frameRate.roundToInt().coerceAtLeast(1)
            "${shortEdge}p • ${fps}fps"
        }
    }

    Scaffold(
        containerColor = StudioColors.ObsidianDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { StudioSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioColors.ObsidianDeep)
                    .statusBarsPadding()
            ) {
                when {
                    isInVideoEditor -> {
                        VideoEditorTopBar(
                            specSummaryPill = streamSummaryPill,
                            canExport = state.analysisResult != null,
                            onBack = onExitVideoEditor,
                            onOpenSpecs = {
                                if (state.analysisResult != null) showStreamSpecsDialog = true
                            },
                            onOpenExport = onOpenExport
                        )
                    }

                    isInPhotoEditor -> {
                        val photoTitle = if (state.imageStudio.selectedImages.size > 1) {
                            stringResource(R.string.img_batch_count, state.imageStudio.selectedImages.size)
                        } else {
                            state.imageStudio.activeImage?.displayName
                                ?: stringResource(R.string.nav_images)
                        }
                        PhotoEditorTopBar(
                            title = photoTitle,
                            activeQueueCount = activeQueueCount,
                            onBack = onExitPhotoEditor,
                            onPickImages = onPickImages,
                            onOpenQueueHub = onOpenQueueSheet
                        )
                    }

                    else -> {
                        HomeHubTopBar(
                            activeQueueCount = activeQueueCount,
                            hasApiKey = state.hasApiKey,
                            onOpenQueueHub = onOpenQueueSheet,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = StudioColors.BorderSubtle
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                StudioBottomNavigationBar(
                    activeTab = state.homeTab,
                    activeQueueCount = activeQueueCount,
                    onSelectTab = onSelectHomeTab
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.errorBanner.isNullOrBlank()) {
                StudioErrorBanner(
                    message = state.errorBanner,
                    onDismiss = onDismissError,
                    onRetry = if (isInVideoEditor && state.analysisResult != null) onRunAiGrade else null
                )
            }

            when (state.homeTab) {
                HomeTab.VIDEO -> {
                    if (state.selectedVideoUri == null) {
                        StudioEmptyStateCard(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = stringResource(R.string.empty_title),
                            description = stringResource(R.string.empty_description),
                            primaryActionLabel = stringResource(R.string.action_import_video),
                            primaryActionIcon = Icons.Rounded.VideoLibrary,
                            onPrimaryAction = onPickVideo,
                            modifier = Modifier.padding(top = 6.dp)
                        )

                        QuickRecentExportsStrip(
                            entries = state.exportHistory,
                            onOpenEntry = onOpenMedia,
                            onViewAll = { onSelectHomeTab(HomeTab.HISTORY) }
                        )

                        StudioPrivacyBadge()
                    } else {
                        if (state.isExportPreviewMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StudioColors.ElectricCyanContainer)
                                    .border(1.dp, StudioColors.ElectricCyan, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.export_preview_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.ElectricCyan
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onExitExportPreview(true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_back_to_export),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { onStartExport(false) },
                                        modifier = Modifier.weight(1.2f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.ElectricCyan,
                                            contentColor = StudioColors.OnElectricCyan
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MovieCreation,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.export_start),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        VideoPreviewViewport(
                            player = player,
                            compareSplitEnabled = state.compareSplitEnabled && !state.isExportPreviewMode,
                            splitPosition = state.splitPosition,
                            holdOriginal = state.holdOriginal && !state.isExportPreviewMode,
                            isMuted = state.isMuted,
                            showHistogramOverlay = state.showLiveHistogramOverlay,
                            isCapturingFrame = state.isCapturingFrame,
                            histogramStats = state.analysisResult?.histogramStats,
                            liveLumaReading = liveLumaReading,
                            onToggleCompare = onToggleCompare,
                            onSplitPositionChange = onSplitPositionChange,
                            onHoldOriginalChange = onHoldOriginalChange,
                            onToggleMute = onToggleMute,
                            onToggleHistogramOverlay = onToggleHistogramOverlay,
                            onExtractFrameToImage = onExtractFrameToImage
                        )

                        if (state.isAnalyzingVideo) {
                            StudioLoadingCard(message = stringResource(R.string.analyzing_video))
                        }

                        if (!state.isExportPreviewMode) {
                            GradingControlsPanel(
                                state = state,
                                liveLumaReading = liveLumaReading,
                                onSelectTab = onSelectTab,
                                onRunAiGrade = onRunAiGrade,
                                onRunOfflineGrade = onRunOfflineGrade,
                                onUpdateParams = onUpdateParams,
                                onSelectLut = onSelectLut,
                                onLutIntensityChange = onLutIntensityChange,
                                onUpdateTrimRange = onUpdateTrimRange,
                                onApplyTrimFinished = onApplyTrimFinished,
                                onSelectAudioMode = onSelectAudioMode,
                                onSelectAspectRatio = onSelectAspectRatio,
                                onSaveCustomPreset = { name -> onSaveCustomPreset(name, PresetKind.VIDEO) },
                                onApplyCustomPreset = onApplyCustomPreset,
                                onDeleteCustomPreset = onDeleteCustomPreset,
                                onReset = onResetGrading
                            )
                        }
                    }
                }

                HomeTab.IMAGES -> {
                    ImageStudioTab(
                        state = state.imageStudio,
                        customImagePresets = customImagePresets,
                        recentHistory = state.exportHistory,
                        onPickImages = onPickImages,
                        onSelectActiveIndex = onSelectActiveImageIndex,
                        onUpdateConfig = onUpdateImageConfig,
                        onSplitPositionChange = onImageSplitPositionChange,
                        onRunAiPhotoAutoTune = onRunAiPhotoAutoTune,
                        onResetEnhancements = onResetImageEnhancements,
                        onSaveCustomImagePreset = { name -> onSaveCustomPreset(name, PresetKind.IMAGE) },
                        onApplyCustomPreset = onApplyCustomPreset,
                        onDeleteCustomPreset = onDeleteCustomPreset,
                        onStartOptimizeQueue = onStartImageOptimizeQueue,
                        onShareUris = onShareMultipleImages,
                        onOpenRecentMedia = onOpenMedia,
                        onViewAllHistory = { onSelectHomeTab(HomeTab.HISTORY) }
                    )
                }

                HomeTab.HISTORY -> {
                    HistoryTab(
                        queueSnapshot = state.queueSnapshot,
                        historyEntries = state.exportHistory,
                        onCancelQueue = onCancelExport,
                        onClearFinishedQueue = onClearFinishedQueue,
                        onShareBatchUris = onShareMultipleImages,
                        onOpenEntry = onOpenMedia,
                        onShareEntry = onShareMedia,
                        onDeleteEntry = onDeleteHistoryEntry,
                        onClearHistory = onClearHistory
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Stream Specifications modal triggered by tapping the Editor Top Bar spec pill
    if (showStreamSpecsDialog) {
        val meta = state.analysisResult?.metadata
        if (meta != null) {
            StreamSpecsDialog(
                metadata = meta,
                exportConfig = state.exportConfig,
                aspectRatio = state.aspectRatio,
                effectiveDurationMs = state.trimRange.effectiveDurationMs(meta.durationMs),
                onChangeVideo = onPickVideo,
                onDismiss = { showStreamSpecsDialog = false }
            )
        }
    }

    if (state.showExportSheet) {
        val meta = state.analysisResult?.metadata
        val totalDur = meta?.durationMs ?: 0L
        ExportBottomSheet(
            exportConfig = state.exportConfig,
            exportState = state.exportState,
            aspectRatio = state.aspectRatio,
            audioMode = state.audioMode,
            sourceWidth = meta?.displayWidth ?: 1920,
            sourceHeight = meta?.displayHeight ?: 1080,
            sourceFps = meta?.frameRate ?: 30f,
            effectiveDurationMs = state.trimRange.effectiveDurationMs(totalDur),
            onSelectPreset = onSelectExportPreset,
            onUpdateCustom = onUpdateCustomExport,
            onPreviewExport = onEnterExportPreview,
            onStartExport = { onStartExport(false) },
            onQueueExport = { onStartExport(true) },
            onCancelExport = onCancelExport,
            onShareMedia = onShareMedia,
            onOpenMedia = onOpenMedia,
            onDismiss = onDismissExport
        )
    }

    if (state.showQueueSheet) {
        ExportQueueBottomSheet(
            queueSnapshot = state.queueSnapshot,
            onCancelActiveExport = onCancelExport,
            onRemovePendingItem = onRemovePendingQueueItem,
            onClearFinishedQueue = onClearFinishedQueue,
            onShareBatchUris = onShareMultipleImages,
            onOpenFullHistory = { onSelectHomeTab(HomeTab.HISTORY) },
            onDismiss = onDismissQueueSheet
        )
    }

    if (state.showSettingsDialog) {
        SettingsDialog(
            hasApiKey = state.hasApiKey,
            savedKeyMasked = state.savedKeyMasked,
            storedEndpointLabel = state.apiKeyEndpointLabel,
            geminiModelId = state.geminiModelId,
            saveStatusMessage = state.apiKeySaveMessage,
            saveStatusIsError = state.apiKeySaveIsError,
            isTestingKey = state.isTestingApiKey,
            apiKeyTestResult = state.apiKeyTestResult,
            selectedLanguage = state.appLanguage,
            onSaveApiKey = onSaveApiKey,
            onSaveModelId = onSaveModelId,
            onClearApiKey = onClearApiKey,
            onTestApiKey = onTestApiKey,
            onSelectLanguage = onSelectLanguage,
            onDismiss = onDismissSettings
        )
    }

    // Copyable Export Error Dialog
    if (!state.exportErrorDialogDetails.isNullOrBlank()) {
        val clipboardManager = LocalClipboardManager.current
        var copied by remember(state.exportErrorDialogDetails) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = onDismissExportErrorDialog,
            containerColor = StudioColors.CardSurface,
            titleContentColor = StudioColors.DestructiveRed,
            textContentColor = StudioColors.TextPrimary,
            title = {
                Text(
                    text = stringResource(R.string.export_error_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.ObsidianDeep)
                        .border(1.dp, StudioColors.DestructiveRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        LtrText(
                            text = state.exportErrorDialogDetails,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextPrimary,
                            maxLines = 24
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(state.exportErrorDialogDetails))
                        copied = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.ElectricCyan,
                        contentColor = StudioColors.OnElectricCyan
                    )
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(if (copied) R.string.action_copied else R.string.action_copy_error))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExportErrorDialog) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = StudioColors.TextSecondary
                    )
                }
            }
        )
    }

    // Global Crash Catcher (Black Box) AlertDialog shown automatically on next launch
    if (!state.lastCrashLog.isNullOrBlank()) {
        val clipboardManager = LocalClipboardManager.current
        var copiedCrash by remember(state.lastCrashLog) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { },
            containerColor = StudioColors.CardSurface,
            titleContentColor = StudioColors.WarningAmber,
            textContentColor = StudioColors.TextPrimary,
            title = {
                Text(
                    text = stringResource(R.string.crash_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.ObsidianDeep)
                        .border(1.dp, StudioColors.WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        LtrText(
                            text = state.lastCrashLog,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextPrimary,
                            maxLines = 200
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(state.lastCrashLog))
                        copiedCrash = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.ElectricCyan,
                        contentColor = StudioColors.OnElectricCyan
                    )
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(if (copiedCrash) R.string.action_copied else R.string.action_copy_error))
                }
            },
            dismissButton = {
                TextButton(onClick = onClearLastCrashLog) {
                    Text(
                        text = stringResource(R.string.action_clear),
                        color = StudioColors.DestructiveRed
                    )
                }
            }
        )
    }
}

/**
 * Minimal Home Hub Top App Bar: compact vector H emblem + "H Converter" title ONLY,
 * followed by two accessible 48dp x 48dp icon buttons (Export Queue + Settings).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeHubTopBar(
    activeQueueCount: Int,
    hasApiKey: Boolean,
    onOpenQueueHub: () -> Unit,
    onOpenSettings: () -> Unit
) {
    TopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = StudioColors.ObsidianDeep,
            titleContentColor = StudioColors.TextPrimary
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioBrandEmblem(size = 30.dp)
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        actions = {
            IconButton(
                onClick = onOpenQueueHub,
                modifier = Modifier.size(48.dp)
            ) {
                if (activeQueueCount > 0) {
                    BadgedBox(
                        badge = {
                            Badge(
                                containerColor = StudioColors.ElectricCyan,
                                contentColor = StudioColors.OnElectricCyan
                            ) {
                                LtrText(
                                    text = activeQueueCount.toString(),
                                    style = StudioTextStyles.TabularMetricSmall,
                                    color = StudioColors.OnElectricCyan
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueuePlayNext,
                            contentDescription = stringResource(R.string.action_export_queue),
                            tint = StudioColors.ElectricCyan
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.QueuePlayNext,
                        contentDescription = stringResource(R.string.action_export_queue),
                        tint = StudioColors.TextSecondary
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = if (hasApiKey) StudioColors.TextPrimary else StudioColors.WarningAmber
                )
            }
        }
    )
}

/**
 * Minimal Video Editor Top Bar:
 * - Start: 48dp Back button
 * - Center: Tappable LTR-isolated technical summary pill (e.g. `1080p • 60fps`) opening StreamSpecsDialog
 * - End: High-contrast Electric Cyan Export CTA with rounded vector icon
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoEditorTopBar(
    specSummaryPill: String?,
    canExport: Boolean,
    onBack: () -> Unit,
    onOpenSpecs: () -> Unit,
    onOpenExport: () -> Unit
) {
    CenterAlignedTopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = StudioColors.ObsidianDeep,
            titleContentColor = StudioColors.TextPrimary
        ),
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = StudioColors.TextPrimary
                )
            }
        },
        title = {
            if (!specSummaryPill.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(StudioColors.CardSurface)
                        .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenSpecs)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LtrText(
                        text = specSummaryPill,
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.specs_dialog_title),
                        tint = StudioColors.ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary,
                    maxLines = 1
                )
            }
        },
        actions = {
            Button(
                onClick = onOpenExport,
                enabled = canExport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.ElectricCyan,
                    contentColor = StudioColors.OnElectricCyan,
                    disabledContainerColor = StudioColors.ElevatedSurface,
                    disabledContentColor = StudioColors.TextMuted
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.action_export),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoEditorTopBar(
    title: String,
    activeQueueCount: Int,
    onBack: () -> Unit,
    onPickImages: () -> Unit,
    onOpenQueueHub: () -> Unit
) {
    TopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = StudioColors.ObsidianDeep,
            titleContentColor = StudioColors.TextPrimary
        ),
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = StudioColors.TextPrimary
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            if (activeQueueCount > 0) {
                IconButton(
                    onClick = onOpenQueueHub,
                    modifier = Modifier.size(48.dp)
                ) {
                    BadgedBox(
                        badge = {
                            Badge(
                                containerColor = StudioColors.ElectricCyan,
                                contentColor = StudioColors.OnElectricCyan
                            ) {
                                LtrText(
                                    text = activeQueueCount.toString(),
                                    style = StudioTextStyles.TabularMetricSmall,
                                    color = StudioColors.OnElectricCyan
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueuePlayNext,
                            contentDescription = stringResource(R.string.action_export_queue),
                            tint = StudioColors.ElectricCyan
                        )
                    }
                }
            }
            IconButton(
                onClick = onPickImages,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = stringResource(R.string.img_add_more),
                    tint = StudioColors.TextSecondary
                )
            }
        }
    )
}

@Composable
private fun StudioBottomNavigationBar(
    activeTab: HomeTab,
    activeQueueCount: Int,
    onSelectTab: (HomeTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioColors.CardSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = StudioColors.BorderSubtle
        )
        NavigationBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = StudioColors.CardSurface,
            contentColor = StudioColors.TextPrimary,
            tonalElevation = 0.dp
        ) {
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = StudioColors.ElectricCyan,
                selectedTextColor = StudioColors.ElectricCyan,
                indicatorColor = StudioColors.ElectricCyanContainer,
                unselectedIconColor = StudioColors.TextSecondary,
                unselectedTextColor = StudioColors.TextSecondary
            )

            NavigationBarItem(
                selected = activeTab == HomeTab.VIDEO,
                onClick = { onSelectTab(HomeTab.VIDEO) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = stringResource(R.string.nav_video)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_video),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = itemColors
            )

            NavigationBarItem(
                selected = activeTab == HomeTab.IMAGES,
                onClick = { onSelectTab(HomeTab.IMAGES) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.nav_images)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_images),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = itemColors
            )

            NavigationBarItem(
                selected = activeTab == HomeTab.HISTORY,
                onClick = { onSelectTab(HomeTab.HISTORY) },
                icon = {
                    if (activeQueueCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = StudioColors.ElectricCyan,
                                    contentColor = StudioColors.OnElectricCyan
                                ) {
                                    LtrText(
                                        text = activeQueueCount.toString(),
                                        style = StudioTextStyles.TabularMetricSmall,
                                        color = StudioColors.OnElectricCyan
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = stringResource(R.string.nav_history)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = stringResource(R.string.nav_history)
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_history),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = itemColors
            )
        }
    }
}
