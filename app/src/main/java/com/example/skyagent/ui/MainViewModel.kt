package com.example.skyagent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SkyAgentApp
import com.example.skyagent.core.PermissionHelper
import com.example.skyagent.data.AgentUiState
import com.example.skyagent.data.ApprovalMatrix
import com.example.skyagent.data.ConnectionTestResult
import com.example.skyagent.data.PermissionSnapshot
import com.example.skyagent.data.ProviderConfig
import com.example.skyagent.data.ProviderPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SkyAgentTab(val route: String, val labelAr: String) {
    CONTROL("control", "التشغيل"),
    API("api", "ربط API"),
    PERMISSIONS("permissions", "الصلاحيات")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SkyAgentApp
    private val settings = app.settingsRepository
    private val controller = app.agentController

    val agentState: StateFlow<AgentUiState> = controller.state
    val activeConfig: StateFlow<ProviderConfig> = settings.activeConfig
    val configsByPreset: StateFlow<Map<ProviderPreset, ProviderConfig>> = settings.configsByPreset
    val approvalMatrix: StateFlow<ApprovalMatrix> = settings.approvalMatrix
    val protectedPackages: StateFlow<List<String>> = settings.protectedPackages

    private val _selectedTab = MutableStateFlow(SkyAgentTab.CONTROL)
    val selectedTab: StateFlow<SkyAgentTab> = _selectedTab.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.snapshot(application))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _testResult = MutableStateFlow<ConnectionTestResult>(ConnectionTestResult.Idle)
    val testResult: StateFlow<ConnectionTestResult> = _testResult.asStateFlow()

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    fun selectTab(tab: SkyAgentTab) {
        _selectedTab.value = tab
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.snapshot(app)
    }

    fun selectPreset(preset: ProviderPreset) {
        settings.selectPreset(preset)
        _testResult.value = ConnectionTestResult.Idle
    }

    fun saveProviderConfig(config: ProviderConfig) {
        settings.saveProviderConfig(config)
        _uiNotice.value = "تم حفظ إعدادات ${config.preset.titleAr} بأمان محلياً."
    }

    fun testConnection(config: ProviderConfig) {
        settings.saveProviderConfig(config)
        _testResult.value = ConnectionTestResult.Testing
        viewModelScope.launch {
            _testResult.value = app.apiClient.testConnection(config)
        }
    }

    fun updateApprovalMatrix(matrix: ApprovalMatrix) {
        settings.updateApprovalMatrix(matrix)
    }

    fun addProtectedPackage(pkg: String): Boolean {
        val added = settings.addProtectedPackage(pkg)
        _uiNotice.value = if (added) {
            "تمت إضافة «${pkg.trim()}» إلى قائمة الحماية."
        } else {
            "أدخل اسم حزمة صحيح مثل com.example.bank (غير مكرر)."
        }
        return added
    }

    fun removeProtectedPackage(pkg: String) {
        settings.removeProtectedPackage(pkg)
        _uiNotice.value = "تمت إزالة «$pkg» من قائمة الحماية."
    }

    fun runGoal(goal: String) {
        controller.startGoal(goal)
    }

    fun emergencyStop() {
        controller.emergencyStop()
    }

    fun approvePendingAction() {
        controller.approvePendingAction()
    }

    fun denyPendingAction() {
        controller.denyPendingAction()
    }

    fun clearLogs() {
        controller.clearLogs()
    }

    fun consumeNotice() {
        _uiNotice.value = null
    }
}
