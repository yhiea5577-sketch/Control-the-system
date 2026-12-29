package com.example

import android.app.Activity
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cybermind.ai.configureAppCheck
import com.example.cybermind.permissions.PermissionKind
import com.example.cybermind.ui.ConsoleAndVoiceScreen
import com.example.cybermind.ui.CyberMindViewModel
import com.example.cybermind.ui.DiagnosticsScreen
import com.example.cybermind.ui.GamingModeScreen
import com.example.cybermind.ui.HomeCommandScreen
import com.example.cybermind.ui.MainTab
import com.example.cybermind.ui.PermissionsScreen
import com.example.ui.theme.CyberMindTheme
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.ObsidianSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check setup with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge rendering with proper WindowInsets handling.
        enableEdgeToEdge()

        setContent {
            CyberMindTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NexusAiApp()
                }
            }
        }
    }
}

@Composable
private fun NexusAiApp(vm: CyberMindViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val operatingMode by vm.operatingMode.collectAsStateWithLifecycle()
    val agentState by vm.agentState.collectAsStateWithLifecycle()
    val activePlan by vm.activePlan.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
    val isPaused by vm.isPaused.collectAsStateWithLifecycle()
    val lastError by vm.lastError.collectAsStateWithLifecycle()
    val pendingConfirmation by vm.pendingConfirmation.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val isAccessibilityConnected by vm.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isOverlayRunning by vm.isOverlayRunning.collectAsStateWithLifecycle()
    val orbSizeDp by vm.orbSizeDp.collectAsStateWithLifecycle()
    val orbOpacity by vm.orbOpacity.collectAsStateWithLifecycle()
    val touchSlots by vm.touchSlots.collectAsStateWithLifecycle()
    val activePreset by vm.activePreset.collectAsStateWithLifecycle()
    val pointerTargetCount by vm.pointerTargetCount.collectAsStateWithLifecycle()
    val touchSensitivity by vm.touchSensitivity.collectAsStateWithLifecycle()
    val metrics by vm.performanceMetrics.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val voiceLocale by vm.voiceLocale.collectAsStateWithLifecycle()
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val tasksHistory by vm.tasksHistory.collectAsStateWithLifecycle()
    val recentLogs by vm.recentLogs.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val isChatStreaming by vm.isChatStreaming.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val externalConfig by vm.externalProviderConfig.collectAsStateWithLifecycle()
    val sixFingerMessage by vm.sixFingerPreviewMessage.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        vm.refreshPermissions()
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            vm.startMediaProjectionService(res.resultCode, data)
        }
        vm.refreshPermissions()
    }

    pendingConfirmation?.let { confirm ->
        AlertDialog(
            onDismissRequest = { vm.respondToConfirmation(false) },
            title = { Text("تأكيد أمني مطلوب") },
            text = { Text(confirm.reasonAr) },
            confirmButton = {
                Button(
                    onClick = { vm.respondToConfirmation(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyCrimson),
                    modifier = Modifier.testTag("safety_approve_button")
                ) {
                    Text("موافق، نفّذ", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { vm.respondToConfirmation(false) },
                    modifier = Modifier.testTag("safety_deny_button")
                ) {
                    Text("إلغاء الإجراء")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.titleAr
                                    )
                                },
                                label = { Text(tab.titleAr, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.titleAr
                                    )
                                },
                                label = { Text(tab.titleAr, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    when (selectedTab) {
                        MainTab.HOME -> HomeCommandScreen(
                            operatingMode = operatingMode,
                            agentState = agentState,
                            statusMessage = statusMessage,
                            isOnline = isOnline,
                            isAccessibilityConnected = isAccessibilityConnected,
                            isOverlayRunning = isOverlayRunning,
                            touchSlots = touchSlots,
                            orbSizeDp = orbSizeDp,
                            orbOpacity = orbOpacity,
                            metrics = metrics,
                            voiceState = voiceState,
                            sixFingerPreviewMessage = sixFingerMessage,
                            onSelectMode = vm::setOperatingMode,
                            onToggleOverlay = vm::toggleOverlayService,
                            onUpdateOrbAppearance = vm::updateOverlayAppearance,
                            onTestSixFinger = vm::runSixFingerWaveDemo,
                            onOpenConsole = { vm.selectTab(MainTab.CONSOLE) },
                            onOpenPermissions = { vm.selectTab(MainTab.PERMISSIONS) },
                            onPauseTask = vm::pauseTask,
                            onResumeTask = vm::resumeTask,
                            onEmergencyStop = vm::emergencyStop,
                            modifier = contentModifier
                        )
                        MainTab.CONSOLE -> ConsoleAndVoiceScreen(
                            operatingMode = operatingMode,
                            agentState = agentState,
                            activePlan = activePlan,
                            statusMessage = statusMessage,
                            isPaused = isPaused,
                            lastError = lastError,
                            tasksHistory = tasksHistory,
                            chatMessages = chatMessages,
                            isChatStreaming = isChatStreaming,
                            chatError = chatError,
                            voiceState = voiceState,
                            voiceLocale = voiceLocale,
                            onSelectVoiceLocale = vm::setVoiceLocale,
                            onStartTask = vm::startTask,
                            onPauseTask = vm::pauseTask,
                            onResumeTask = vm::resumeTask,
                            onEmergencyStop = vm::emergencyStop,
                            onClearError = vm::clearTaskError,
                            onDeleteTask = vm::deleteTask,
                            onSendChat = vm::sendSyrianMessage,
                            onStartMic = vm::startVoiceListening,
                            onInterruptVoice = vm::interruptVoice,
                            modifier = contentModifier
                        )
                        MainTab.GAMING -> GamingModeScreen(
                            slots = touchSlots,
                            activePreset = activePreset,
                            pointerTargetCount = pointerTargetCount,
                            sensitivity = touchSensitivity,
                            metrics = metrics,
                            verificationNote = sixFingerMessage,
                            onSelectPreset = vm::selectGamingPreset,
                            onSelectPointerTarget = vm::selectPointerTarget,
                            onSensitivityChange = vm::setTouchSensitivity,
                            onMoveSlot = vm::moveGamingSlot,
                            onTriggerRole = vm::triggerGamingRole,
                            onVerifyMaxTouches = vm::runSixFingerWaveDemo,
                            onEmergencyStop = vm::emergencyStop,
                            modifier = contentModifier
                        )
                        MainTab.PERMISSIONS -> PermissionsScreen(
                            permissions = permissions,
                            onRefresh = vm::refreshPermissions,
                            onRequestPermission = { item ->
                                when (item.kind) {
                                    PermissionKind.MEDIA_PROJECTION -> {
                                        if (item.isGranted) {
                                            vm.stopMediaProjectionService()
                                        } else {
                                            val mpm = context.getSystemService(MediaProjectionManager::class.java)
                                            mpm?.createScreenCaptureIntent()?.let {
                                                mediaProjectionLauncher.launch(it)
                                            }
                                        }
                                    }
                                    PermissionKind.RUNTIME, PermissionKind.NOTIFICATIONS -> {
                                        val perm = item.runtimePermission
                                        if (perm != null && !item.isGranted) {
                                            runtimePermLauncher.launch(perm)
                                        } else {
                                            vm.settingsIntentFor(PermissionKind.NOTIFICATIONS)?.let {
                                                runCatching { context.startActivity(it) }
                                            }
                                        }
                                    }
                                    else -> {
                                        vm.settingsIntentFor(item.kind)?.let {
                                            runCatching { context.startActivity(it) }
                                        }
                                    }
                                }
                            },
                            modifier = contentModifier
                        )
                        MainTab.DIAGNOSTICS -> DiagnosticsScreen(
                            metrics = metrics,
                            statusMatrix = vm.buildHonestStatusMatrix(),
                            externalConfig = externalConfig,
                            recentLogs = recentLogs,
                            onSelectProvider = vm::selectAiProvider,
                            onSaveExternalConfig = vm::saveExternalProvider,
                            onClearLogs = vm::clearLogs,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.HOME -> if (selected) Icons.Rounded.Hub else Icons.Outlined.Hub
    MainTab.CONSOLE -> if (selected) Icons.Rounded.RecordVoiceOver else Icons.Outlined.RecordVoiceOver
    MainTab.GAMING -> if (selected) Icons.Rounded.SportsEsports else Icons.Outlined.SportsEsports
    MainTab.PERMISSIONS -> if (selected) Icons.Rounded.Security else Icons.Outlined.Security
    MainTab.DIAGNOSTICS -> if (selected) Icons.Rounded.Analytics else Icons.Outlined.Analytics
}
