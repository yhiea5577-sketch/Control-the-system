package com.example.skyagent.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.SkyAgentApp
import com.example.skyagent.data.ScreenSnapshot
import com.example.skyagent.data.UiNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class SkydiveAccessibilityService : AccessibilityService() {

    @Volatile
    private var lastKnownPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            lastKnownPackage = pkg
            if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                runCatching { SkyAgentApp.instance.agentController.updateActivePackage(pkg) }
            }
        }
    }

    override fun onInterrupt() {
        // No continuous audio/vibration feedback to interrupt.
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun currentPackageName(): String {
        val rootPkg = rootInActiveWindow?.packageName?.toString().orEmpty()
        return if (rootPkg.isNotBlank() && rootPkg != packageName) rootPkg else lastKnownPackage
    }

    fun captureScreenSnapshot(): ScreenSnapshot {
        val (width, height) = getScreenSize()
        val root = findTargetRootNode()
        val nodes = mutableListOf<UiNodeInfo>()
        var pkg = lastKnownPackage

        if (root != null) {
            pkg = root.packageName?.toString().orEmpty().ifBlank { pkg }
            collectNodes(root, width, height, nodes)
        }

        return ScreenSnapshot(
            packageName = pkg,
            screenWidth = width,
            screenHeight = height,
            nodes = nodes
        )
    }

    private fun findTargetRootNode(): AccessibilityNodeInfo? {
        val active = rootInActiveWindow
        if (active != null && active.packageName?.toString() != packageName) {
            return active
        }
        val windowList = windows
        if (windowList != null) {
            for (window in windowList) {
                val root = window.root ?: continue
                val pkg = root.packageName?.toString().orEmpty()
                if (pkg.isNotBlank() && pkg != packageName && !pkg.contains("systemui")) {
                    return root
                }
            }
        }
        return active
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        screenW: Int,
        screenH: Int,
        out: MutableList<UiNodeInfo>
    ) {
        if (node == null || out.size >= 110) return
        if (!node.isVisibleToUser) return

        val rect = Rect()
        node.getBoundsInScreen(rect)
        val hasSize = rect.width() > 4 && rect.height() > 4
        val insideScreen = rect.centerX() in 0..screenW && rect.centerY() in 0..screenH

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val isInteractive = node.isClickable || node.isEditable || node.isScrollable

        if (hasSize && insideScreen && (text.isNotEmpty() || desc.isNotEmpty() || isInteractive)) {
            out.add(
                UiNodeInfo(
                    index = out.size + 1,
                    text = text.take(64),
                    contentDesc = desc.take(64),
                    className = node.className?.toString().orEmpty(),
                    centerX = rect.centerX(),
                    centerY = rect.centerY(),
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    scrollable = node.isScrollable
                )
            )
        }

        val count = node.childCount
        for (i in 0 until count) {
            collectNodes(node.getChild(i), screenW, screenH, out)
            if (out.size >= 110) break
        }
    }

    suspend fun performTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    suspend fun performSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 320L): Boolean {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(120L, 900L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    suspend fun performType(x: Float, y: Float, text: String): Boolean {
        performTap(x, y)
        delay(280L)

        val root = findTargetRootNode() ?: rootInActiveWindow
        val targetNode = root?.let {
            findEditableAt(it, x.toInt(), y.toInt())
                ?: it.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: findFirstEditable(it)
        } ?: return false

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun performGlobalBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performGlobalHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    private fun findEditableAt(node: AccessibilityNodeInfo?, x: Int, y: Int): AccessibilityNodeInfo? {
        if (node == null || !node.isVisibleToUser) return null
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.contains(x, y)) return null

        for (i in 0 until node.childCount) {
            val found = findEditableAt(node.getChild(i), x, y)
            if (found != null) return found
        }
        return if (node.isEditable) node else null
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null || !node.isVisibleToUser) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private suspend fun dispatchGestureAwait(gesture: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!accepted && cont.isActive) {
                cont.resume(false)
            }
        }

    @Suppress("DEPRECATION")
    private fun getScreenSize(): Pair<Int, Int> {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(100) to bounds.height().coerceAtLeast(100)
        } else {
            val metrics = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(100) to metrics.heightPixels.coerceAtLeast(100)
        }
    }

    companion object {
        @Volatile
        var instance: SkydiveAccessibilityService? = null
            private set
    }
}
