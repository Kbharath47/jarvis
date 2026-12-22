package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

private const val TAG = "JarvisAccessibility"

class JarvisAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(TAG, "Jarvis Accessibility Automation Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.packageName?.toString()?.let { pkg ->
            if (pkg.isNotBlank()) {
                lastForegroundPackage = pkg
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Jarvis Accessibility Service interrupted")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun performNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    fun performQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
    fun performTakeScreenshot(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }

    fun performLockScreen(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }

    fun scrollVertical(forward: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.5f
        val startY = if (forward) dm.heightPixels * 0.72f else dm.heightPixels * 0.30f
        val endY = if (forward) dm.heightPixels * 0.28f else dm.heightPixels * 0.74f

        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun scrollHorizontal(swipeLeft: Boolean): Boolean {
        val dm = resources.displayMetrics
        val y = dm.heightPixels * 0.5f
        val startX = if (swipeLeft) dm.widthPixels * 0.80f else dm.widthPixels * 0.20f
        val endX = if (swipeLeft) dm.widthPixels * 0.20f else dm.widthPixels * 0.80f

        val path = Path().apply {
            moveTo(startX, y)
            lineTo(endX, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    /**
     * Dispatches a real finger tap gesture at exact screen pixel coordinates and fires
     * the visual holographic pointer ripple.
     */
    fun tapAtPixels(x: Float, y: Float, label: String = "TAP"): Boolean {
        val dm = resources.displayMetrics
        val clampedX = x.coerceIn(4f, (dm.widthPixels - 4).toFloat())
        val clampedY = y.coerceIn(4f, (dm.heightPixels - 4).toFloat())
        onPointerVisual?.invoke(clampedX, clampedY, label)

        val path = Path().apply { moveTo(clampedX, clampedY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 75L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    /**
     * Normalized 0..1000 screen coordinate tap (used by SkyDive Screen Agent & directional taps).
     */
    fun tapNormalized(normX: Int, normY: Int, label: String = "POINTER"): Boolean {
        val dm = resources.displayMetrics
        val px = (normX.coerceIn(0, 1000) / 1000f) * dm.widthPixels
        val py = (normY.coerceIn(0, 1000) / 1000f) * dm.heightPixels
        return tapAtPixels(px, py, label)
    }

    /**
     * Finds visible text / contentDescription, executes ACTION_CLICK, and falls back to a
     * physical gesture tap at node center while showing the pointer ripple.
     */
    fun clickVisibleText(query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(clean)
        for (node in matches) {
            if (clickNodeOrGestureTap(node, clean)) return true
        }
        return findAndClickByDescription(root, clean)
    }

    /**
     * Taps the Nth (1-based) meaningful clickable card/button/item on screen (e.g. "open second video").
     */
    fun tapClickableItemByIndex(oneBasedIndex: Int): Boolean {
        val root = rootInActiveWindow ?: return false
        val dm = resources.displayMetrics
        val items = ArrayList<AccessibilityNodeInfo>()
        collectClickableContentNodes(root, dm.heightPixels, items)
        val idx = (oneBasedIndex - 1).coerceAtLeast(0)
        val target = items.getOrNull(idx) ?: return false
        val label = (target.text ?: target.contentDescription)?.toString()?.take(16) ?: "#$oneBasedIndex"
        return clickNodeOrGestureTap(target, label)
    }

    /**
     * Voice Keypad: injects text into the focused field or first visible editable input box on screen,
     * optionally submitting with Enter / Send / Search.
     */
    fun typeTextIntoField(text: String, submitAfter: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val editable = if (focused != null && focused.isEditable) {
            focused
        } else {
            findFirstEditableNode(root)
        } ?: return false

        val rect = Rect()
        editable.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            onHighlightVisual?.invoke(rect.left, rect.top, rect.right, rect.bottom, "KEYPAD")
            onPointerVisual?.invoke(rect.centerX().toFloat(), rect.centerY().toFloat(), "KEYPAD")
        }

        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val setOk = editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        if (setOk && submitAfter) {
            handler.postDelayed({ pressEnterOrSend() }, 350L)
        }
        return setOk
    }

    fun clearFocusedField(): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
            ?: findFirstEditableNode(root)
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun pressEnterOrSend(): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
                return true
            }
        }
        val actionLabels = listOf("Send", "Search", "Go", "Done", "Submit", "Next")
        for (lbl in actionLabels) {
            if (clickVisibleText(lbl)) return true
        }
        return false
    }

    fun scheduleWhatsAppSendIfReady() {
        handler.postDelayed({
            val root = rootInActiveWindow ?: return@postDelayed
            if (root.packageName?.toString()?.contains("whatsapp", ignoreCase = true) == true) {
                val sendNodes = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
                for (node in sendNodes) {
                    if (clickNodeOrGestureTap(node, "SEND")) break
                }
            }
        }, 1600L)
    }

    fun readVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active screen window detected."
        val pkg = root.packageName?.toString()?.substringAfterLast('.') ?: "app"
        val snippets = linkedSetOf<String>()
        collectReadableText(root, snippets, maxItems = 10)
        return if (snippets.isEmpty()) {
            "You are in $pkg, but no readable text labels are exposed right now."
        } else {
            "Screen $pkg shows: ${snippets.joinToString("; ")}."
        }
    }

    /**
     * Rich structured dump of visible inputs, switches, clickable targets, and key labels
     * for the SkyDive multi-step AI phone-control loop.
     */
    fun dumpInteractiveUiTree(): String {
        val root = rootInActiveWindow ?: return ""
        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(1)
        val h = dm.heightPixels.coerceAtLeast(1)
        val pkg = root.packageName?.toString() ?: "unknown"
        val lines = ArrayList<String>()
        collectUiTreeLines(root, w, h, lines, maxLines = 34)
        if (lines.isEmpty()) return "ForegroundApp=$pkg"
        return "ForegroundApp=$pkg\n" + lines.joinToString("\n")
    }

    /**
     * Finds a visible system toggle row (e.g. Wi-Fi, Bluetooth, Dark theme, Hotspot) and clicks it.
     */
    fun toggleNamedSettingOnScreen(settingLabel: String): Boolean {
        val clean = settingLabel.trim()
        if (clean.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val candidates = listOf(clean) + when (clean.lowercase()) {
            "dark", "dark mode", "dark theme" -> listOf("Dark theme", "Dark mode", "Dark")
            "wifi", "wi-fi" -> listOf("Wi-Fi", "Use Wi-Fi", "Internet")
            "bluetooth" -> listOf("Bluetooth", "Use Bluetooth")
            "hotspot" -> listOf("Wi-Fi hotspot", "Mobile Hotspot", "Hotspot", "Use hotspot")
            "mobile data", "data" -> listOf("Mobile data", "SIMs", "Data")
            "dnd", "do not disturb" -> listOf("Do Not Disturb")
            "battery saver" -> listOf("Battery Saver", "Power saving")
            "location", "gps" -> listOf("Use location", "Location")
            "airplane", "flight mode" -> listOf("Airplane mode", "Flight mode")
            else -> emptyList()
        }
        for (q in candidates) {
            val matches = root.findAccessibilityNodeInfosByText(q)
            for (node in matches) {
                if (clickNodeOrGestureTap(node, q)) return true
            }
        }
        return false
    }

    private fun collectUiTreeLines(
        node: AccessibilityNodeInfo?,
        screenW: Int,
        screenH: Int,
        out: MutableList<String>,
        maxLines: Int,
    ) {
        if (node == null || out.size >= maxLines) return
        if (!node.isVisibleToUser) return
        val label = (node.text ?: node.contentDescription ?: node.hintText)?.toString()?.trim().orEmpty()
        val r = Rect()
        node.getBoundsInScreen(r)
        val visibleRect = !r.isEmpty && r.bottom > 0 && r.top < screenH && r.right > 0 && r.left < screenW
        if (visibleRect && label.isNotBlank()) {
            val nx = ((r.centerX().toFloat() / screenW) * 1000).toInt().coerceIn(0, 1000)
            val ny = ((r.centerY().toFloat() / screenH) * 1000).toInt().coerceIn(0, 1000)
            val tag = when {
                node.isEditable -> "INPUT"
                node.isCheckable -> if (node.isChecked) "SWITCH:ON" else "SWITCH:OFF"
                node.isClickable -> "BTN"
                label.length >= 3 -> "TXT"
                else -> ""
            }
            if (tag.isNotEmpty()) {
                out.add("[$tag \"${label.replace("\n", " ").take(42)}\" @($nx,$ny)]")
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxLines) break
            collectUiTreeLines(node.getChild(i), screenW, screenH, out, maxLines)
        }
    }

    private fun collectClickableContentNodes(
        node: AccessibilityNodeInfo?,
        screenH: Int,
        out: MutableList<AccessibilityNodeInfo>,
    ) {
        if (node == null || out.size >= 15) return
        if (node.isClickable && node.isEnabled) {
            val r = Rect()
            node.getBoundsInScreen(r)
            val hasLabel = !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank()
            // Skip tiny top status bar buttons; keep meaningful interactive items
            if (r.top > screenH * 0.08f && r.width() > 48 && r.height() > 40 && (hasLabel || r.height() > 110)) {
                out.add(node)
                return
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= 15) break
            collectClickableContentNodes(node.getChild(i), screenH, out)
        }
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            findFirstEditableNode(node.getChild(i))?.let { return it }
        }
        return null
    }

    private fun collectReadableText(
        node: AccessibilityNodeInfo?,
        out: MutableSet<String>,
        maxItems: Int,
    ) {
        if (node == null || out.size >= maxItems) return
        val txt = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
        if (txt.length in 2..80) {
            out.add(txt)
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectReadableText(node.getChild(i), out, maxItems)
        }
    }

    private fun findAndClickByDescription(node: AccessibilityNodeInfo?, query: String): Boolean {
        if (node == null) return false
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (text.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)) {
            if (clickNodeOrGestureTap(node, query)) return true
        }
        for (i in 0 until node.childCount) {
            if (findAndClickByDescription(node.getChild(i), query)) return true
        }
        return false
    }

    private fun clickNodeOrGestureTap(startNode: AccessibilityNodeInfo?, label: String): Boolean {
        var current: AccessibilityNodeInfo? = startNode
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) {
                val rect = Rect()
                current.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    onHighlightVisual?.invoke(rect.left, rect.top, rect.right, rect.bottom, label)
                    onPointerVisual?.invoke(rect.centerX().toFloat(), rect.centerY().toFloat(), label)
                }
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                if (!rect.isEmpty) {
                    return tapAtPixels(rect.centerX().toFloat(), rect.centerY().toFloat(), label)
                }
            }
            current = current.parent
            depth++
        }
        // Fallback: tap bounds of the matched text node directly even if wrapper didn't mark isClickable
        val fallbackRect = Rect()
        startNode?.getBoundsInScreen(fallbackRect)
        if (!fallbackRect.isEmpty) {
            onHighlightVisual?.invoke(fallbackRect.left, fallbackRect.top, fallbackRect.right, fallbackRect.bottom, label)
            return tapAtPixels(fallbackRect.centerX().toFloat(), fallbackRect.centerY().toFloat(), label)
        }
        return false
    }

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set

        @Volatile
        var lastForegroundPackage: String = ""
            private set

        var onPointerVisual: ((xPx: Float, yPx: Float, label: String) -> Unit)? = null
        var onHighlightVisual: ((leftPx: Int, topPx: Int, rightPx: Int, bottomPx: Int, label: String) -> Unit)? = null

        val isConnected: Boolean
            get() = instance != null
    }
}
