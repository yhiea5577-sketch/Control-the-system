package com.example.skyagent.ui

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skyagent.core.PermissionHelper
import com.example.skyagent.overlay.FloatingBubbleService
import com.example.skyagent.ui.screens.ApiSettingsScreen
import com.example.skyagent.ui.screens.ControlScreen
import com.example.skyagent.ui.screens.PermissionsScreen
import com.example.ui.theme.SkyAgentTheme
import com.example.ui.theme.SoapBorder
import com.example.ui.theme.SoapInkMuted
import com.example.ui.theme.SoapPearlBlue
import com.example.ui.theme.SoapPrimary
import com.example.ui.theme.SoapPrimaryDeep
import com.example.ui.theme.SoapPrimarySoft
import com.example.ui.theme.SoapPureWhite
import com.example.ui.theme.SoapShadowAmbient

@Composable
fun SkyAgentAppRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val activeConfig by viewModel.activeConfig.collectAsStateWithLifecycle()
    val configsByPreset by viewModel.configsByPreset.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val approvalMatrix by viewModel.approvalMatrix.collectAsStateWithLifecycle()
    val protectedPackages by viewModel.protectedPackages.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiNotice) {
        uiNotice?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeNotice()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SoapPureWhite, SoapPearlBlue, Color(0xFFEAF2FD))
                )
            )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                SoapBottomNavigationBar(
                    selectedTab = selectedTab,
                    onSelectTab = viewModel::selectTab
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab_transition"
                    ) { tab ->
                        when (tab) {
                            SkyAgentTab.CONTROL -> ControlScreen(
                                agentState = agentState,
                                activeConfig = activeConfig,
                                permissions = permissions,
                                onToggleOverlay = {
                                    if (agentState.isOverlayRunning) {
                                        FloatingBubbleService.stop(context)
                                    } else {
                                        if (!Settings.canDrawOverlays(context)) {
                                            PermissionHelper.openOverlaySettings(context)
                                        } else {
                                            FloatingBubbleService.start(context)
                                        }
                                    }
                                },
                                onRunGoal = viewModel::runGoal,
                                onEmergencyStop = viewModel::emergencyStop,
                                onApprove = viewModel::approvePendingAction,
                                onDeny = viewModel::denyPendingAction,
                                onClearLogs = viewModel::clearLogs,
                                onOpenPermissions = { viewModel.selectTab(SkyAgentTab.PERMISSIONS) },
                                onOpenApi = { viewModel.selectTab(SkyAgentTab.API) }
                            )

                            SkyAgentTab.API -> ApiSettingsScreen(
                                activeConfig = activeConfig,
                                configsByPreset = configsByPreset,
                                testResult = testResult,
                                onSelectPreset = viewModel::selectPreset,
                                onSaveConfig = viewModel::saveProviderConfig,
                                onTestConnection = viewModel::testConnection
                            )

                            SkyAgentTab.PERMISSIONS -> PermissionsScreen(
                                permissions = permissions,
                                approvalMatrix = approvalMatrix,
                                protectedPackages = protectedPackages,
                                onOpenAccessibility = { PermissionHelper.openAccessibilitySettings(context) },
                                onOpenOverlay = { PermissionHelper.openOverlaySettings(context) },
                                onRequestMicrophone = {
                                    if (permissions.microphoneGranted) {
                                        PermissionHelper.openAppDetailsSettings(context)
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notificationsGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        PermissionHelper.openAppDetailsSettings(context)
                                    }
                                },
                                onUpdateApprovalMatrix = viewModel::updateApprovalMatrix,
                                onAddProtectedPackage = viewModel::addProtectedPackage,
                                onRemoveProtectedPackage = viewModel::removeProtectedPackage
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoapBottomNavigationBar(
    selectedTab: SkyAgentTab,
    onSelectTab: (SkyAgentTab) -> Unit
) {
    val barShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, barShape, ambientColor = SoapShadowAmbient, spotColor = SoapShadowAmbient)
            .clip(barShape)
            .background(Brush.verticalGradient(listOf(SoapPureWhite, SoapPearlBlue)))
            .border(1.dp, SoapBorder, barShape)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.fillMaxWidth()
        ) {
            SkyAgentTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val icon = when (tab) {
                    SkyAgentTab.CONTROL -> if (selected) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle
                    SkyAgentTab.API -> if (selected) Icons.Rounded.Api else Icons.Outlined.Api
                    SkyAgentTab.PERMISSIONS -> if (selected) Icons.Rounded.Shield else Icons.Outlined.Shield
                }
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("nav_tab_${tab.route}"),
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.labelAr,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    label = {
                        Text(
                            text = tab.labelAr,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = SoapPrimaryDeep,
                        selectedTextColor = SoapPrimaryDeep,
                        indicatorColor = SoapPrimarySoft,
                        unselectedIconColor = SoapInkMuted,
                        unselectedTextColor = SoapInkMuted
                    )
                )
            }
        }
    }
}
