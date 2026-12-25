package com.chromapro.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chromapro.studio.BuildConfig
import com.chromapro.studio.R
import com.chromapro.studio.ai.ApiKeyTestResult
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.model.AppLanguage
import com.chromapro.studio.security.ApiKeyStore
import com.chromapro.studio.ui.theme.ChromaColors

@OptIn(ExperimentalLayoutApi::class)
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChromaColors.SurfaceDark,
        titleContentColor = ChromaColors.TextPrimary,
        textContentColor = ChromaColors.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_api_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.CyanAccent
                )

                Text(
                    text = if (hasApiKey && savedKeyMasked.isNotEmpty()) {
                        "${stringResource(R.string.settings_api_status_set, storedEndpointLabel)}\n$savedKeyMasked"
                    } else {
                        stringResource(R.string.settings_api_status_missing)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasApiKey) ChromaColors.EmeraldAccent else ChromaColors.AmberAccent
                )

                if (!saveStatusMessage.isNullOrBlank()) {
                    val bannerColor = if (saveStatusIsError) ChromaColors.RoseAccent else ChromaColors.EmeraldAccent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bannerColor.copy(alpha = 0.14f))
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

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.settings_api_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { revealKey = !revealKey }) {
                            Icon(
                                imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation()
                )

                if (activePreviewRoute.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_route_preview, activePreviewRoute),
                        style = MaterialTheme.typography.labelSmall,
                        color = ChromaColors.CyanAccent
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
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChromaColors.CyanAccent,
                            contentColor = ChromaColors.Obsidian
                        )
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }

                    if (hasApiKey) {
                        OutlinedButton(
                            onClick = {
                                onClearApiKey()
                                apiKeyInput = ""
                            },
                            modifier = Modifier.weight(0.75f)
                        ) {
                            Text(text = stringResource(R.string.action_clear))
                        }
                    }
                }

                HorizontalDivider(color = ChromaColors.BorderSubtle)

                // Editable Gemini Model field (default: gemini-3.5-flash-lite)
                Text(
                    text = stringResource(R.string.settings_model_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.CyanAccent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.settings_model_hint)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                    OutlinedButton(
                        onClick = { onSaveModelId(modelInput) }
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                }

                // Real "Test Key" button
                OutlinedButton(
                    onClick = { onTestApiKey(apiKeyInput, modelInput) },
                    enabled = !isTestingKey && (cleanedPreview.isNotEmpty() || hasApiKey),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isTestingKey) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ChromaColors.CyanAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.action_testing_key))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_test_key))
                    }
                }

                if (apiKeyTestResult != null) {
                    val accent = if (apiKeyTestResult.success) ChromaColors.EmeraldAccent else ChromaColors.RoseAccent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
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
                            Text(
                                text = apiKeyTestResult.endpointLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                        }
                        Text(
                            text = apiKeyTestResult.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChromaColors.TextPrimary
                        )
                    }
                }

                HorizontalDivider(color = ChromaColors.BorderSubtle)

                Text(
                    text = stringResource(R.string.settings_language_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChromaColors.CyanAccent
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val languages = listOf(
                        AppLanguage.SYSTEM to R.string.lang_system,
                        AppLanguage.ENGLISH to R.string.lang_english,
                        AppLanguage.ARABIC to R.string.lang_arabic
                    )
                    languages.forEach { (lang, labelRes) ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChromaColors.CyanMuted,
                                selectedLabelColor = ChromaColors.CyanAccent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.settings_version_footer, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChromaColors.TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_close),
                    color = ChromaColors.CyanAccent
                )
            }
        }
    )
}
