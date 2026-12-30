package com.example.skyagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skyagent.data.ConnectionTestResult
import com.example.skyagent.data.ProviderConfig
import com.example.skyagent.data.ProviderPreset
import com.example.skyagent.ui.components.SoapBadgePill
import com.example.skyagent.ui.components.SoapButton
import com.example.skyagent.ui.components.SoapButtonStyle
import com.example.skyagent.ui.components.SoapCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SoapBorder
import com.example.ui.theme.SoapDanger
import com.example.ui.theme.SoapDangerBorder
import com.example.ui.theme.SoapDangerInk
import com.example.ui.theme.SoapDangerSoft
import com.example.ui.theme.SoapInk
import com.example.ui.theme.SoapInkMuted
import com.example.ui.theme.SoapInkSecondary
import com.example.ui.theme.SoapPearlBlue
import com.example.ui.theme.SoapPrimary
import com.example.ui.theme.SoapPrimaryDeep
import com.example.ui.theme.SoapPrimarySoft
import com.example.ui.theme.SoapPureWhite
import com.example.ui.theme.SoapSuccess
import com.example.ui.theme.SoapSuccessBorder
import com.example.ui.theme.SoapSuccessInk
import com.example.ui.theme.SoapSuccessSoft

@Composable
fun ApiSettingsScreen(
    activeConfig: ProviderConfig,
    configsByPreset: Map<ProviderPreset, ProviderConfig>,
    testResult: ConnectionTestResult,
    onSelectPreset: (ProviderPreset) -> Unit,
    onSaveConfig: (ProviderConfig) -> Unit,
    onTestConnection: (ProviderConfig) -> Unit
) {
    var baseUrl by remember(activeConfig.preset) { mutableStateOf(activeConfig.baseUrl) }
    var modelName by remember(activeConfig.preset) { mutableStateOf(activeConfig.modelName) }
    var apiKey by remember(activeConfig.preset) { mutableStateOf(activeConfig.apiKey) }
    var showKey by remember { mutableStateOf(false) }

    LaunchedEffect(activeConfig) {
        baseUrl = activeConfig.baseUrl
        modelName = activeConfig.modelName
        apiKey = activeConfig.apiKey
    }

    val currentDraft = ProviderConfig(
        preset = activeConfig.preset,
        baseUrl = baseUrl,
        modelName = modelName,
        apiKey = apiKey
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("api_settings_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "ربط مزوّدي الذكاء الاصطناعي",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoapInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "اتصل بأي منصة عبر مفتاح API الخاص بك. تُحفظ جميع المفاتيح محلياً بتشفير Android Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoapInkSecondary
                )
            }
        }

        // Preset Selector Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderPreset.entries.forEach { preset ->
                    val isSelected = preset == activeConfig.preset
                    val hasSavedKey = configsByPreset[preset]?.apiKey?.isNotBlank() == true

                    SoapCard(
                        onClick = { onSelectPreset(preset) },
                        cornerRadius = 22.dp,
                        elevation = if (isSelected) 14.dp else 8.dp,
                        topColor = if (isSelected) SoapPrimarySoft else SoapPureWhite,
                        bottomColor = if (isSelected) Color(0xFFE7F0FE) else SoapPearlBlue,
                        borderColor = if (isSelected) SoapPrimary else SoapBorder,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("preset_card_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) SoapPrimary else SoapPureWhite)
                                    .border(
                                        width = if (isSelected) 0.dp else 1.5.dp,
                                        color = SoapBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(SoapPureWhite)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.titleAr,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) SoapPrimaryDeep else SoapInk
                                )
                                Text(
                                    text = preset.subtitleAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoapInkSecondary
                                )
                            }

                            if (hasSavedKey) {
                                SoapBadgePill(
                                    text = "مهيأ",
                                    backgroundColor = SoapSuccessSoft,
                                    contentColor = SoapSuccessInk
                                )
                            }
                        }
                    }
                }
            }
        }

        // Editable Provider Credentials Card
        item {
            SoapCard(cornerRadius = 24.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = SoapPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "إعدادات ${activeConfig.preset.titleAr}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoapInk
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = activeConfig.preset.helperHintAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoapInkMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "الرابط الأساسي (Base URL)",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoapInkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_base_url_input"),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, color = SoapInk),
                    placeholder = {
                        Text(
                            text = activeConfig.preset.defaultBaseUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = SoapInkMuted
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoapPrimary,
                        unfocusedBorderColor = SoapBorder,
                        focusedContainerColor = SoapPureWhite,
                        unfocusedContainerColor = Color(0xFFF9FBFF)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "اسم النموذج (Model Name)",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoapInkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_model_input"),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, color = SoapInk),
                    placeholder = {
                        Text(
                            text = activeConfig.preset.defaultModel,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = SoapInkMuted
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoapPrimary,
                        unfocusedBorderColor = SoapBorder,
                        focusedContainerColor = SoapPureWhite,
                        unfocusedContainerColor = Color(0xFFF9FBFF)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "مفتاح API",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoapInkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input"),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, color = SoapInk),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier.testTag("toggle_api_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "إخفاء المفتاح" else "إظهار المفتاح",
                                tint = SoapInkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    placeholder = {
                        Text(
                            text = "ألصق مفتاح API هنا…",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoapInkMuted
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoapPrimary,
                        unfocusedBorderColor = SoapBorder,
                        focusedContainerColor = SoapPureWhite,
                        unfocusedContainerColor = Color(0xFFF9FBFF)
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SoapButton(
                        onClick = { onSaveConfig(currentDraft) },
                        style = SoapButtonStyle.SECONDARY,
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("save_api_config_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("حفظ الإعدادات", style = MaterialTheme.typography.labelLarge)
                    }

                    SoapButton(
                        onClick = { onTestConnection(currentDraft) },
                        enabled = testResult !is ConnectionTestResult.Testing,
                        style = SoapButtonStyle.PRIMARY,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("test_api_connection_button")
                    ) {
                        if (testResult is ConnectionTestResult.Testing) {
                            CircularProgressIndicator(
                                color = SoapPureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.NetworkCheck,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (testResult is ConnectionTestResult.Testing) "جاري الفحص…" else "فحص الاتصال بالمنصة",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Live Test Result Card
        if (testResult !is ConnectionTestResult.Idle && testResult !is ConnectionTestResult.Testing) {
            item {
                when (testResult) {
                    is ConnectionTestResult.Success -> {
                        SoapCard(
                            topColor = SoapSuccessSoft,
                            bottomColor = SoapPureWhite,
                            borderColor = SoapSuccessBorder,
                            cornerRadius = 22.dp,
                            modifier = Modifier.testTag("api_test_success_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SoapSuccess,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "نجح الاتصال بالمنصة (${testResult.latencyMs} مللي ثانية)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SoapSuccessInk
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = testResult.responseText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoapInk
                            )
                        }
                    }
                    is ConnectionTestResult.Failure -> {
                        SoapCard(
                            topColor = SoapDangerSoft,
                            bottomColor = SoapPureWhite,
                            borderColor = SoapDangerBorder,
                            cornerRadius = 22.dp,
                            modifier = Modifier.testTag("api_test_failure_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = SoapDanger,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "تعذّر الاتصال بالمنصة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SoapDangerInk
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = testResult.errorText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = SoapDangerInk
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
