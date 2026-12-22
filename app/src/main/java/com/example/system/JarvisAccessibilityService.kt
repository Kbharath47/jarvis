package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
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
        // Track active package cleanly for cross-app context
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

    fun clickVisibleText(query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(clean)
        for (node in matches) {
            if (clickNodeOrAncestor(node)) {
                return true
            }
        }
        return findAndClickByDescription(root, clean)
    }

    fun scheduleWhatsAppSendIfReady() {
        handler.postDelayed({
            val root = rootInActiveWindow ?: return@postDelayed
            if (root.packageName?.toString()?.contains("whatsapp", ignoreCase = true) == true) {
                val sendNodes = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
                for (node in sendNodes) {
                    if (clickNodeOrAncestor(node)) break
                }
            }
        }, 1600L)
    }

    fun readVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active screen window detected."
        val pkg = root.packageName?.toString()?.substringAfterLast('.') ?: "app"
        val snippets = linkedSetOf<String>()
        collectReadableText(root, snippets, maxItems = 8)
        return if (snippets.isEmpty()) {
            "You are in $pkg, but no readable text labels are exposed right now."
        } else {
            "Screen $pkg shows: ${snippets.joinToString("; ")}."
        }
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
            if (clickNodeOrAncestor(node)) return true
        }
        for (i in 0 until node.childCount) {
            if (findAndClickByDescription(node.getChild(i), query)) return true
        }
        return false
    }

    private fun clickNodeOrAncestor(startNode: AccessibilityNodeInfo?): Boolean {
        var current: AccessibilityNodeInfo? = startNode
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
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

        val isConnected: Boolean
            get() = instance != null
    }
}
