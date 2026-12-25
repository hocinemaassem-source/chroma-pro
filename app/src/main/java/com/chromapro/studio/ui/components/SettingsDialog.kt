package com.chromapro.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chromapro.studio.BuildConfig
import com.chromapro.studio.R
import com.chromapro.studio.ai.ApiKeyTestResult
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.security.ApiKeyStore
import com.chromapro.studio.ui.theme.StudioColors

private val RECOMMENDED_GEMINI_MODELS = listOf(
    GeminiColoristClient.DEFAULT_MODEL_ID,
    "gemini-2.5-flash",
    "gemini-2.5-pro"
)

/**
 * Full-Screen Pro Dark Media Studio Settings Screen with grouped cards,
 * live Gemini connection status pill, strict LTR isolation for API Key & Model fields,
 * quick model presets, and RTL/LTR language switcher.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    hasApiKey: Boolean,
    savedKeyMasked: String,
    storedEndpointLabel: String,
    geminiModelId: String,
    saveStatusMessage: String?,
    saveStatusIsError: Boolean,
    isTestingKey: Boolean,
    apiKeyTestResult: ApiKeyTestResult?,
    selectedLanguage: AppLanguage,
    onSaveApiKey: (String) -> Boolean,
    onSaveModelId: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestApiKey: (String, String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var modelInput by remember(geminiModelId) { mutableStateOf(geminiModelId) }
    var revealKey by remember { mutableStateOf(false) }

    val cleanedPreview = remember(apiKeyInput) { ApiKeyStore.cleanKeyInput(apiKeyInput) }
    val activePreviewRoute = remember(cleanedPreview) {
        if (cleanedPreview.isNotEmpty()) GeminiColoristClient.detectEndpointLabel(cleanedPreview) else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = StudioColors.ObsidianDeep,
            contentColor = StudioColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioColors.ObsidianDeep,
                        titleContentColor = StudioColors.TextPrimary
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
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
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderSubtle)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // CARD 1: Gemini AI Connection
                    SettingsStudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = StudioColors.ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_connection_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StudioColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Live Connection Status Pill (Green dot Connected vs Muted dot Offline)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (hasApiKey) StudioColors.SuccessGreenContainer else StudioColors.ElevatedSurface
                                    )
                                    .border(
                                        1.dp,
                                        if (hasApiKey) StudioColors.SuccessGreen.copy(alpha = 0.45f) else StudioColors.BorderSubtle,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (hasApiKey) StudioColors.SuccessGreen else StudioColors.TextMuted
                                        )
                                )
                                Text(
                                    text = stringResource(
                                        if (hasApiKey) R.string.settings_status_connected else R.string.settings_status_offline
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasApiKey) StudioColors.SuccessGreen else StudioColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }

                        if (hasApiKey && savedKeyMasked.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.ObsidianDeep)
                                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                LtrText(
                                    text = savedKeyMasked,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.SuccessGreen
                                )
                                LtrText(
                                    text = storedEndpointLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.TextSecondary
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.settings_api_status_missing),
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSecondary
                            )
                        }

                        if (!saveStatusMessage.isNullOrBlank()) {
                            val bannerColor = if (saveStatusIsError) StudioColors.DestructiveRed else StudioColors.SuccessGreen
                            val bannerBg = if (saveStatusIsError) StudioColors.DestructiveRedContainer else StudioColors.SuccessGreenContainer
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bannerBg)
                                    .border(1.dp, bannerColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (saveStatusIsError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = bannerColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = saveStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerColor
                                )
                            }
                        }

                        // Strictly LTR-isolated API Key field with 48dp visibility toggle
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = TextDirection.Ltr,
                                    fontFeatureSettings = "tnum"
                                ),
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.settings_api_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = StudioColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { revealKey = !revealKey },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = StudioColors.TextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation()
                            )
                        }

                        if (activePreviewRoute.isNotEmpty()) {
                            LtrText(
                                text = activePreviewRoute,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.ElectricCyan
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (cleanedPreview.isNotEmpty()) {
                                        val savedOk = onSaveApiKey(apiKeyInput)
                                        if (savedOk) apiKeyInput = ""
                                    }
                                },
                                enabled = cleanedPreview.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.ElectricCyan,
                                    contentColor = StudioColors.OnElectricCyan
                                )
                            ) {
                                Text(text = stringResource(R.string.action_save), style = MaterialTheme.typography.labelLarge)
                            }

                            if (hasApiKey) {
                                OutlinedButton(
                                    onClick = {
                                        onClearApiKey()
                                        apiKeyInput = ""
                                    },
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_clear),
                                        color = StudioColors.DestructiveRed
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onTestApiKey(apiKeyInput, modelInput) },
                            enabled = !isTestingKey && (cleanedPreview.isNotEmpty() || hasApiKey),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isTestingKey) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = StudioColors.ElectricCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.action_testing_key))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.NetworkCheck,
                                    contentDescription = null,
                                    tint = StudioColors.ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_test_key),
                                    color = StudioColors.TextPrimary
                                )
                            }
                        }

                        if (apiKeyTestResult != null) {
                            val accent = if (apiKeyTestResult.success) StudioColors.SuccessGreen else StudioColors.DestructiveRed
                            val bg = if (apiKeyTestResult.success) StudioColors.SuccessGreenContainer else StudioColors.DestructiveRedContainer
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (apiKeyTestResult.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    LtrText(
                                        text = apiKeyTestResult.endpointLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                }
                                LtrText(
                                    text = apiKeyTestResult.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.TextPrimary,
                                    maxLines = 4
                                )
                            }
                        }
                    }

                    // CARD 2: Gemini Model Selector (Quick Presets + Editable Custom LTR Field)
                    SettingsStudioCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = StudioColors.ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_model_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioColors.TextPrimary
                            )
                        }

                        Text(
                            text = stringResource(R.string.settings_model_presets),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RECOMMENDED_GEMINI_MODELS.forEach { presetModel ->
                                val selected = geminiModelId.equals(presetModel, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        modelInput = presetModel
                                        onSaveModelId(presetModel)
                                    },
                                    label = {
                                        LtrText(
                                            text = presetModel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) StudioColors.ElectricCyan else StudioColors.TextSecondary
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StudioColors.ElectricCyanContainer,
                                        selectedLabelColor = StudioColors.ElectricCyan,
                                        containerColor = StudioColors.ObsidianDeep,
                                        labelColor = StudioColors.TextSecondary
                                    )
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_model_custom),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = modelInput,
                                    onValueChange = { modelInput = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = TextDirection.Ltr,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    placeholder = {
                                        LtrText(
                                            text = GeminiColoristClient.DEFAULT_MODEL_ID,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextMuted
                                        )
                                    }
                                )
                            }
                            Button(
                                onClick = { onSaveModelId(modelInput) },
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.ElevatedSurface,
                                    contentColor = StudioColors.ElectricCyan
                                )
                            ) {
                                Text(text = stringResource(R.string.action_save), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    // CARD 3: Interface Language & Layout Direction
                    SettingsStudioCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = StudioColors.ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_language_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioColors.TextPrimary
                            )
                        }

                        val languages = listOf(
                            AppLanguage.SYSTEM to R.string.lang_system,
                            AppLanguage.ARABIC to R.string.lang_arabic,
                            AppLanguage.ENGLISH to R.string.lang_english
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            languages.forEach { (lang, labelRes) ->
                                val selected = selectedLanguage == lang
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) StudioColors.ElectricCyanContainer else StudioColors.ObsidianDeep
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) StudioColors.ElectricCyan else StudioColors.BorderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectLanguage(lang) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) StudioColors.ElectricCyan else StudioColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // Footer: LTR-isolated Version + Build badge
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LtrText(
                            text = "H Converter v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsStudioCard(
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.CardSurface)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        content()
    }
}
