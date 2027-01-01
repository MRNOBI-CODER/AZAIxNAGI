package com.azai.commander.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiStateBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * AZAI's Eyes + Hands (v7.0):
 * - Reads live screen resolution, UI hierarchy, hints, checked states & icon resource IDs
 * - Clicks elements by text, contentDescription, hintText, or resource ID (with coordinate fallback)
 * - Types text with clipboard fallback + optional auto-submit
 * - Supports 4-direction swipes (UP, DOWN, LEFT, RIGHT)
 * - Monitors Instagram Reels / YouTube Shorts time for Focus Guard dost roast
 */
class AzaiAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var reelsStartMs: Long = 0L
    private var accumulatedReelsMs: Long = 0L
    private var lastRoastAtMin: Int = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        val isShortVideoApp = pkg == "com.instagram.android" || pkg == "com.google.android.youtube"
        if (isShortVideoApp) {
            val root = rootInActiveWindow
            val isReelsOrShorts = root != null && (
                hasNodeText(root, "Reels") ||
                hasNodeText(root, "Shorts") ||
                pkg == "com.instagram.android" && hasViewIdContaining(root, "clips")
            )
            if (isReelsOrShorts) {
                val now = System.currentTimeMillis()
                if (reelsStartMs == 0L) reelsStartMs = now
                val delta = now - reelsStartMs
                if (delta in 1000..15000) {
                    accumulatedReelsMs += delta
                }
                reelsStartMs = now
                val mins = (accumulatedReelsMs / 60000L).toInt()
                AzaiStateBus.setReelsMinutes(mins)

                scope.launch {
                    val cfg = AzaiApp.instance.preferences.getConfig()
                    if (cfg.focusGuardEnabled && mins >= cfg.focusGuardLimitMinutes && mins > lastRoastAtMin) {
                        lastRoastAtMin = mins
                        AzaiCoreService.instance?.injectPromptFromSystem(
                            "FOCUS GUARD ALERT: User ne aaj $mins minute Reels/Shorts scroll kar liya hai (limit ${cfg.focusGuardLimitMinutes} min). Dost ki tarah pyaar se roast kar aur puch ki kya main app band kar dun?"
                        )
                    }
                }
            } else {
                reelsStartMs = 0L
            }
        } else {
            reelsStartMs = 0L
        }
    }

    override fun onInterrupt() {}

    fun dumpScreenUiTree(maxItems: Int = 75): String {
        val root = rootInActiveWindow ?: return "Screen UI unavailable right now."
        val dm = resources.displayMetrics
        val sb = StringBuilder()
        sb.appendLine("Screen: ${dm.widthPixels}x${dm.heightPixels} | App: ${root.packageName ?: "unknown"}")
        var count = 0
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || count >= maxItems) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim().orEmpty()
            } else ""
            val shortId = node.viewIdResourceName?.substringAfterLast("/")?.trim().orEmpty()
            val clickable = node.isClickable
            val editable = node.isEditable

            val hasLabel = text.isNotEmpty() || desc.isNotEmpty() || hint.isNotEmpty()
            val usefulIcon = clickable && shortId.isNotEmpty() && shortId.length <= 28

            if (hasLabel || editable || usefulIcon) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0) {
                    val tag = buildString {
                        if (editable) append("[INPUT]")
                        if (clickable) append("[BTN]")
                        if (node.isChecked) append("[ON]")
                    }
                    val labelParts = listOf(text, desc, hint).filter { it.isNotEmpty() }.distinct()
                    val label = if (labelParts.isNotEmpty()) {
                        labelParts.joinToString(" / ").take(70)
                    } else {
                        "id:$shortId"
                    }
                    sb.appendLine("${" ".repeat(depth.coerceAtMost(3))}$tag $label (${rect.centerX()},${rect.centerY()})")
                    count++
                }
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i), depth + 1)
            }
        }
        walk(root, 0)
        return sb.toString().ifBlank { "No readable UI elements found." }
    }

    fun tapByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val needle = targetText.trim().lowercase()
        if (needle.isEmpty()) return false

        // 1. Exact text/desc match first
        val exactMatch = findNode(root) { n ->
            val t = n.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = n.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            t == needle || d == needle
        }
        // 2. Partial text/desc/hint/id match fallback
        val match = exactMatch ?: findNode(root) { n ->
            val t = n.text?.toString()?.lowercase().orEmpty()
            val d = n.contentDescription?.toString()?.lowercase().orEmpty()
            val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                n.hintText?.toString()?.lowercase().orEmpty()
            } else ""
            val id = n.viewIdResourceName?.substringAfterLast("/")?.lowercase().orEmpty()
            t.contains(needle) || d.contains(needle) || h.contains(needle) || id.contains(needle)
        } ?: return false

        var clickableNode: AccessibilityNodeInfo? = match
        while (clickableNode != null && !clickableNode.isClickable) {
            clickableNode = clickableNode.parent
        }
        if (clickableNode != null && clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        val rect = Rect()
        match.getBoundsInScreen(rect)
        return tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
    }

    fun typeText(text: String, fieldHint: String? = null, submit: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = if (!fieldHint.isNullOrBlank()) {
            val needle = fieldHint.trim().lowercase()
            findNode(root) { n ->
                n.isEditable && (
                    n.text?.toString()?.lowercase().orEmpty().contains(needle) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        n.hintText?.toString()?.lowercase().orEmpty().contains(needle)) ||
                    n.contentDescription?.toString()?.lowercase().orEmpty().contains(needle)
                )
            }
        } else null

        val inputNode = target
            ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findNode(root) { it.isEditable }
            ?: return false

        inputNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        inputNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val typed = if (inputNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            true
        } else {
            try {
                val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("AZAI", text))
                inputNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            } catch (_: Exception) {
                false
            }
        }

        if (typed && submit) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                inputNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            // Also try tapping common Send/Search/Go buttons if visible
            tapByText("Send") || tapByText("Search") || tapByText("Go")
        }
        return typed
    }

    fun scrollScreen(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels / 2f
        val path = Path()
        when (direction.uppercase()) {
            "UP" -> {
                path.moveTo(cx, dm.heightPixels * 0.25f)
                path.lineTo(cx, dm.heightPixels * 0.78f)
            }
            "LEFT" -> {
                path.moveTo(dm.widthPixels * 0.85f, cy)
                path.lineTo(dm.widthPixels * 0.15f, cy)
            }
            "RIGHT" -> {
                path.moveTo(dm.widthPixels * 0.15f, cy)
                path.lineTo(dm.widthPixels * 0.85f, cy)
            }
            else -> { // DOWN
                path.moveTo(cx, dm.heightPixels * 0.78f)
                path.lineTo(cx, dm.heightPixels * 0.25f)
            }
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performNav(action: String): Boolean {
        val code = when (action.uppercase()) {
            "HOME" -> GLOBAL_ACTION_HOME
            "BACK" -> GLOBAL_ACTION_BACK
            "RECENTS" -> GLOBAL_ACTION_RECENTS
            "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
            "QUICK_SETTINGS" -> GLOBAL_ACTION_QUICK_SETTINGS
            "SPLIT_SCREEN" -> GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            "LOCK_SCREEN" -> GLOBAL_ACTION_LOCK_SCREEN
            "POWER_MENU" -> GLOBAL_ACTION_POWER_DIALOG
            else -> return false
        }
        return performGlobalAction(code)
    }

    @Suppress("DEPRECATION")
    fun wakeScreen(): Boolean {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            val wl = pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "AZAI:WakeScreen"
            )
            wl.acquire(4000L)
            wl.release()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun findNode(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val found = findNode(node.getChild(i), predicate)
            if (found != null) return found
        }
        return null
    }

    private fun hasNodeText(node: AccessibilityNodeInfo, needle: String): Boolean =
        findNode(node) { n ->
            n.text?.toString()?.contains(needle, ignoreCase = true) == true ||
            n.contentDescription?.toString()?.contains(needle, ignoreCase = true) == true
        } != null

    private fun hasViewIdContaining(node: AccessibilityNodeInfo, needle: String): Boolean =
        findNode(node) { n ->
            n.viewIdResourceName?.contains(needle, ignoreCase = true) == true
        } != null

    companion object {
        @Volatile
        var instance: AzaiAccessibilityService? = null
            private set
    }
}
