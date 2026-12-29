package com.example

import com.example.cybermind.core.ActionType
import com.example.cybermind.core.AgentAction
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.RiskLevel
import com.example.cybermind.offline.OfflineSilentEngine
import com.example.cybermind.safety.SafetyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CyberMindCoreTest {

    private val safetyEngine = SafetyEngine()
    private val offlineEngine = OfflineSilentEngine()

    @Test
    fun safetyEngineBlocksPaymentAndDeletion() {
        val pay = AgentAction(type = ActionType.TAP_TEXT, targetLabel = "Confirm Order / دفع")
        val delete = AgentAction(type = ActionType.TAP_TEXT, targetLabel = "حذف الحساب")
        assertNotNull(safetyEngine.evaluate(pay))
        assertNotNull(safetyEngine.evaluate(delete))
    }

    @Test
    fun safetyEngineAllowsSafeScrollAndRead() {
        val scroll = AgentAction(type = ActionType.SCROLL_DOWN, targetLabel = "القائمة")
        val read = AgentAction(type = ActionType.READ_SCREEN, targetLabel = "الشاشة")
        assertNull(safetyEngine.evaluate(scroll))
        assertNull(safetyEngine.evaluate(read))
    }

    @Test
    fun safetyEngineClassifiesRiskLevels() {
        assertEquals(RiskLevel.SENSITIVE, safetyEngine.classifyRisk("إرسال رسالة تحويل بنكي"))
        assertEquals(RiskLevel.SAFE, safetyEngine.classifyRisk("فتح القائمة الرئيسية"))
    }

    @Test
    fun offlineEngineBuildsSilentLocalPlanWithoutNetwork() {
        val plan = offlineEngine.buildLocalPlan("ابحث عن الطقس", null)
        assertEquals(OperatingMode.OFFLINE_SILENT, plan.mode)
        assertTrue(plan.steps.isNotEmpty())
        assertTrue(plan.steps.any { it.action.type == ActionType.TYPE_TEXT })
    }

    @Test
    fun offlineEngineSplitsCompoundArabicCommands() {
        val plan = offlineEngine.buildLocalPlan("افتح الإعدادات ثم انزل لتحت ثم اقرأ الشاشة", null)
        assertEquals(OperatingMode.OFFLINE_SILENT, plan.mode)
        assertTrue(plan.steps.any { it.action.type == ActionType.OPEN_APP })
        assertTrue(plan.steps.any { it.action.type == ActionType.SCROLL_DOWN })
        assertTrue(plan.steps.any { it.action.type == ActionType.SUMMARIZE })
    }

    @Test
    fun sevenFingerPresetContainsSevenIndependentRoles() {
        val slots = com.example.cybermind.multitouch.TouchPointManager.defaultPresetSlots(
            com.example.cybermind.multitouch.TouchLayoutPreset.SEVEN_FINGER_PRO
        )
        assertEquals(7, slots.size)
        assertEquals(7, slots.map { it.role }.toSet().size)
    }

    @Test
    fun allSixAiProvidersAreRegistered() {
        val providers = com.example.cybermind.ai.NexusAiProvider.entries
        assertEquals(6, providers.size)
        assertTrue(providers.any { it.displayName.contains("Gemini") })
        assertTrue(providers.any { it.displayName.contains("DeepSeek") })
        assertTrue(providers.any { it.displayName.contains("OpenRouter") })
        assertTrue(providers.any { it.displayName.contains("Claude") })
    }
}
