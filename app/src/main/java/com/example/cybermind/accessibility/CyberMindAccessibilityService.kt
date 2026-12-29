package com.example.cybermind.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.cybermind.vision.ScreenSnapshot
import com.example.cybermind.vision.UiNodeSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Singleton bridge allowing the AI engine & UI to observe live AccessibilityService connection
 * and invoke fast local actions without cloud round trips.
 */
object AccessibilityBridge {
    @Volatile
    var serviceInstance: CyberMindAccessibilityService? = null
        private set

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _latestSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
    val latestSnapshot: StateFlow<ScreenSnapshot?> = _latestSnapshot.asStateFlow()

    fun onServiceConnected(service: CyberMindAccessibilityService) {
        serviceInstance = service
        _isConnected.value = true
    }

    fun onServiceDisconnected() {
        serviceInstance = null
        _isConnected.value = false
    }

    fun updateSnapshot(snapshot: ScreenSnapshot) {
        _latestSnapshot.value = snapshot
    }

    fun captureCurrentScreen(): ScreenSnapshot? = serviceInstance?.buildSnapshot()

    fun clickNodeByText(query: String): Boolean = serviceInstance?.performClickByText(query) == true

    fun typeTextIntoFocusedOrMatching(query: String, text: String): Boolean =
        serviceInstance?.performTypeText(query, text) == true

    fun performGlobal(action: Int): Boolean =
        serviceInstance?.performGlobalAction(action) == true

    suspend fun dispatchGestureAsync(gesture: GestureDescription): Pair<Boolean, Boolean> {
        val service = serviceInstance ?: return false to false
        return suspendCancellableCoroutine { cont ->
            val callback = object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true to true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true to false)
                }
            }
            val dispatched = runCatching {
                service.dispatchGesture(gesture, callback, null)
            }.getOrDefault(false)
            if (!dispatched && cont.isActive) {
                cont.resume(false to false)
            }
        }
    }
}

class CyberMindAccessibilityService : AccessibilityService() {

    private var lastSnapshotTimeMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.onServiceConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val now = System.currentTimeMillis()
        // Throttle snapshot builds to protect Helio G37 CPU & battery
        if (now - lastSnapshotTimeMs < 250L &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) return
        lastSnapshotTimeMs = now
        val snapshot = buildSnapshot()
        if (snapshot != null) {
            AccessibilityBridge.updateSnapshot(snapshot)
        }
    }

    override fun onInterrupt() {
        // Respect system interruption gracefully
    }

    override fun onDestroy() {
        AccessibilityBridge.onServiceDisconnected()
        super.onDestroy()
    }

    fun buildSnapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        val nodes = mutableListOf<UiNodeSummary>()
        var clickable = 0
        var editable = 0
        var hasLoading = false
        var hasError = false
        var hasPopup = false

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 14 || nodes.size >= 140) return
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val cls = node.className?.toString().orEmpty()
            val text = node.text?.toString().orEmpty().trim()
            val desc = node.contentDescription?.toString().orEmpty().trim()
            val viewId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                node.viewIdResourceName.orEmpty()
            } else ""

            if (cls.contains("ProgressBar", true)) hasLoading = true
            if (cls.contains("Dialog", true) || cls.contains("AlertDialog", true)) hasPopup = true
            val combinedLower = "$text $desc".lowercase()
            if (combinedLower.contains("error") || combinedLower.contains("failed") ||
                combinedLower.contains("خطأ") || combinedLower.contains("فشل")
            ) {
                hasError = true
            }
            if (node.isClickable) clickable++
            if (node.isEditable) editable++

            if (text.isNotBlank() || desc.isNotBlank() || node.isClickable || node.isEditable || node.isScrollable) {
                nodes.add(
                    UiNodeSummary(
                        id = "${nodes.size}_$depth",
                        className = cls.substringAfterLast('.'),
                        text = text,
                        contentDesc = desc,
                        viewId = viewId,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isScrollable = node.isScrollable,
                        isChecked = node.isChecked,
                        bounds = rect,
                    )
                )
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)
        val extracted = nodes.mapNotNull { it.displayLabel.takeIf(String::isNotBlank) }.joinToString(" | ")
        val hash = "$pkg|${nodes.size}|${extracted.take(400)}".hashCode()

        return ScreenSnapshot(
            packageName = pkg,
            appLabel = appLabel,
            nodes = nodes,
            extractedText = extracted,
            clickableCount = clickable,
            editableCount = editable,
            hasLoadingIndicator = hasLoading,
            hasErrorIndicator = hasError,
            hasDialogOrPopup = hasPopup,
            structuralHash = hash,
        )
    }

    fun performClickByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(query)
        val target = matches?.firstOrNull { it.isClickable } ?: matches?.firstOrNull()
        if (target != null) {
            return if (target.isClickable) {
                target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } else {
                var p = target.parent
                var depth = 0
                while (p != null && depth < 5) {
                    if (p.isClickable) return p.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    p = p.parent
                    depth++
                }
                target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        return false
    }

    fun performTypeText(query: String, text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val target = if (focused != null && focused.isEditable) {
            focused
        } else {
            findEditableNode(root, query)
        } ?: return false

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) {
            if (query.isBlank()) return node
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) node.hintText?.toString().orEmpty() else ""
            val label = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()} $hint"
            if (label.contains(query, ignoreCase = true)) return node
        }
        for (i in 0 until node.childCount) {
            val found = findEditableNode(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }
}
