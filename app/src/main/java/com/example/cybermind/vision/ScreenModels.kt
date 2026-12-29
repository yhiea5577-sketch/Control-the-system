package com.example.cybermind.vision

import android.graphics.Rect

data class UiNodeSummary(
    val id: String,
    val className: String,
    val text: String,
    val contentDesc: String,
    val viewId: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val isChecked: Boolean,
    val bounds: Rect,
) {
    val displayLabel: String
        get() = text.ifBlank { contentDesc }.ifBlank { viewId.substringAfterLast("/") }
}

data class ScreenSnapshot(
    val packageName: String,
    val appLabel: String,
    val nodes: List<UiNodeSummary>,
    val extractedText: String,
    val clickableCount: Int,
    val editableCount: Int,
    val hasLoadingIndicator: Boolean,
    val hasErrorIndicator: Boolean,
    val hasDialogOrPopup: Boolean,
    val structuralHash: Int,
    val capturedAtMs: Long = System.currentTimeMillis(),
) {
    fun toCompactPromptContext(maxItems: Int = 35): String {
        val sb = StringBuilder()
        sb.appendLine("App: $appLabel ($packageName)")
        sb.appendLine("Interactive elements: $clickableCount clickable, $editableCount editable")
        if (hasLoadingIndicator) sb.appendLine("Notice: Loading indicator visible")
        if (hasErrorIndicator) sb.appendLine("Notice: Error text detected")
        if (hasDialogOrPopup) sb.appendLine("Notice: Popup/Dialog detected")
        nodes
            .filter { it.displayLabel.isNotBlank() || it.isEditable || it.isClickable }
            .take(maxItems)
            .forEachIndexed { idx, n ->
                val flags = buildList {
                    if (n.isClickable) add("tap")
                    if (n.isEditable) add("input")
                    if (n.isScrollable) add("scroll")
                }.joinToString(",")
                sb.appendLine("#$idx [$flags] \"${n.displayLabel.take(60)}\" @(${n.bounds.centerX()},${n.bounds.centerY()})")
            }
        return sb.toString()
    }
}

object ScreenDiffAnalyzer {
    fun hasMeaningfulChange(before: ScreenSnapshot?, after: ScreenSnapshot?): Boolean {
        if (before == null && after == null) return false
        if (before == null || after == null) return true
        return before.packageName != after.packageName || before.structuralHash != after.structuralHash
    }
}
