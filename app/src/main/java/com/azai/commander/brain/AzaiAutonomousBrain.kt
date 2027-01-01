package com.azai.commander.brain

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import com.azai.commander.security.AzaiCrypto
import com.azai.commander.services.AzaiAccessibilityService
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * AZAI v13.1 Autonomous Brain, Persistent Checkpoints & Self-Diagnostic Engine:
 * - Screen-state SHA-256 hash comparison + optional expected/forbidden text postcondition verification
 * - Blind-retry guard blocking repeated taps on unchanged screens
 * - Persistent task checkpointing (ACTIVE / COMPLETED / FAILED / CANCELLED / TIMED_OUT) + last-25 trace
 * - Full Self-Diagnostic Engine reporting real permissions, Keystore health, backup status, and battery policy
 */
object AzaiAutonomousBrain {

    private const val STATE_FILE_NAME = "azai_brain_state.json"
    private const val MAX_TRACE_SIZE = 25

    data class TaskTraceEntry(
        val timestampMs: Long,
        val action: String,
        val verified: Boolean,
        val detail: String
    )

    data class TaskCheckpoint(
        val taskId: String,
        val goal: String,
        val status: String, // ACTIVE, COMPLETED, FAILED, CANCELLED, TIMED_OUT
        val stepIndex: Int,
        val startedAtMs: Long,
        val timeoutMs: Long,
        val lastNote: String
    )

    private val recentTrace = CopyOnWriteArrayList<TaskTraceEntry>()
    private val failedTapCounts = ConcurrentHashMap<String, Int>()

    @Volatile
    private var lastScreenHash: String = ""

    @Volatile
    private var activeCheckpoint: TaskCheckpoint? = null

    private const val DEDUP_WINDOW_MS = 20_000L

    // Tracks recent side-effecting actions (SHA-256 key -> timestampMs, status) to prevent duplicates
    private val recentActionLedger = ConcurrentHashMap<String, Pair<Long, String>>()

    @Volatile
    private var blockedDuplicatesCount: Int = 0

    @Volatile
    private var stateLoaded: Boolean = false

    fun computeScreenSignature(uiTreeDump: String): String {
        return AzaiCrypto.sha256Hex(uiTreeDump.trim()).take(16)
    }

    fun recordPreActionScreen(uiTreeDump: String): String {
        val sig = computeScreenSignature(uiTreeDump)
        lastScreenHash = sig
        return sig
    }

    fun shouldBlockBlindRetry(actionKey: String, currentScreenSig: String, maxRetries: Int = 2): Boolean {
        val key = "$currentScreenSig::$actionKey"
        return (failedTapCounts[key] ?: 0) >= maxRetries
    }

    /**
     * Verifies both screen change AND optional expected/forbidden text postconditions.
     * Prevents false positives where a popup/toast changed the screen hash without fulfilling intent.
     */
    fun verifyScreenChange(
        actionLabel: String,
        beforeSig: String,
        afterUiDump: String,
        actionKey: String,
        expectedText: String? = null,
        forbiddenText: String? = null,
        context: Context? = null
    ): Pair<Boolean, String> {
        val afterSig = computeScreenSignature(afterUiDump)
        val changed = beforeSig.isNotEmpty() && afterSig != beforeSig
        val retryKey = "$beforeSig::$actionKey"

        val normalizedUi = afterUiDump.lowercase()
        val hasExpectedCheck = !expectedText.isNullOrBlank()
        val hasForbiddenCheck = !forbiddenText.isNullOrBlank()
        val expectedOk = !hasExpectedCheck || normalizedUi.contains(expectedText!!.trim().lowercase())
        val forbiddenOk = !hasForbiddenCheck || !normalizedUi.contains(forbiddenText!!.trim().lowercase())

        if (hasExpectedCheck || hasForbiddenCheck) {
            if (expectedOk && forbiddenOk) {
                failedTapCounts.remove(retryKey)
                val status = "VERIFIED_POSTCONDITION_MET"
                recordTrace(actionLabel, true, "$status ($beforeSig -> $afterSig)", context)
                return true to status
            } else {
                val count = (failedTapCounts[retryKey] ?: 0) + 1
                failedTapCounts[retryKey] = count
                val reason = buildString {
                    if (!expectedOk) append("expected '$expectedText' not found")
                    if (!expectedOk && !forbiddenOk) append("; ")
                    if (!forbiddenOk) append("forbidden '$forbiddenText' still present")
                }
                val status = "POSTCONDITION_FAILED ($reason, attempt $count)"
                recordTrace(actionLabel, false, status, context)
                return false to status
            }
        }

        if (changed) {
            failedTapCounts.remove(retryKey)
            val status = "VERIFIED_SCREEN_CHANGED_ONLY"
            recordTrace(actionLabel, true, "Screen changed ($beforeSig -> $afterSig) — confirm expected result if critical", context)
            return true to status
        } else {
            val count = (failedTapCounts[retryKey] ?: 0) + 1
            failedTapCounts[retryKey] = count
            recordTrace(actionLabel, false, "No screen change (attempt $count, sig=$afterSig)", context)
            return false to if (count >= 2) {
                "NO_SCREEN_CHANGE (attempt $count — STOP blind tapping same target, try scroll/coordinate/alternative)"
            } else {
                "NO_SCREEN_CHANGE (verify popup/loading before retrying)"
            }
        }
    }

    /**
     * Action-specific postcondition verifier to avoid false positives such as
     * treating message text still sitting inside a composer as "sent".
     */
    fun verifySendMessagePostcondition(
        target: String,
        messageText: String,
        afterUiDump: String,
        context: Context? = null
    ): Pair<Boolean, String> {
        val ui = afterUiDump.lowercase()
        val msgNorm = messageText.trim().lowercase()
        val composerStillHoldsText = msgNorm.length >= 4 &&
            (ui.contains("type a message") || ui.contains("message")) &&
            ui.contains("edittext") && ui.contains(msgNorm)
        val hasSentHint = ui.contains("sent") || ui.contains("delivered") || ui.contains("double tick") || ui.contains("just now")
        return when {
            composerStillHoldsText -> {
                recordTrace("verify_send($target)", false, "POSTCONDITION_FAILED: text appears stuck in input box", context)
                false to "POSTCONDITION_FAILED_COMPOSER_NOT_CLEARED"
            }
            hasSentHint -> {
                recordTrace("verify_send($target)", true, "VERIFIED_SEND_SIGNAL_DETECTED", context)
                true to "VERIFIED_SEND_SIGNAL_DETECTED"
            }
            else -> {
                recordTrace("verify_send($target)", false, "UNCONFIRMED: send tap dispatched, delivery not independently verified", context)
                false to "DISPATCHED_UNCONFIRMED"
            }
        }
    }

    /**
     * Duplicate-action prevention & crash-safe idempotency guard for side-effecting tools
     * (SMS, WhatsApp, call, notification reply, GitHub commit).
     * Returns null if allowed to proceed, or a human-readable block message if duplicate.
     */
    fun beginIdempotentAction(actionName: String, fingerprintInput: String, context: Context? = null): Pair<String, String?> {
        ensureLoaded(context)
        val key = AzaiCrypto.sha256Hex("$actionName::${fingerprintInput.trim().lowercase()}").take(20)
        val now = System.currentTimeMillis()
        val existing = recentActionLedger[key]
        if (existing != null) {
            val (ts, status) = existing
            val ageMs = now - ts
            if (status == "EXECUTING" && ageMs < DEDUP_WINDOW_MS) {
                blockedDuplicatesCount++
                recordTrace("DEDUP_BLOCK($actionName)", false, "Already EXECUTING (${ageMs / 1000}s ago)", context)
                return key to "[BLOCKED_DUPLICATE] Ye $actionName action abhi chal raha hai — duplicate execute nahi kiya."
            }
            if (status == "COMPLETED" && ageMs < DEDUP_WINDOW_MS) {
                blockedDuplicatesCount++
                recordTrace("DEDUP_BLOCK($actionName)", false, "Already COMPLETED (${ageMs / 1000}s ago)", context)
                return key to "[BLOCKED_DUPLICATE] Ye exact $actionName action ${ageMs / 1000}s pehle hi complete ho chuka tha — duplicate roka gaya."
            }
            if (status == "NEEDS_RECONCILE") {
                blockedDuplicatesCount++
                recordTrace("DEDUP_BLOCK($actionName)", false, "Prior run killed mid-flight (NEEDS_RECONCILE)", context)
                return key to "[NEEDS_RECONCILE] Pichla $actionName action crash/kill ki wajah se beech mein ruka tha. Pehle check kar lo gaya ya nahi, duplicate nahi bheja."
            }
        }
        recentActionLedger[key] = now to "EXECUTING"
        persistState(context)
        return key to null
    }

    fun finishIdempotentAction(key: String, success: Boolean, context: Context? = null) {
        recentActionLedger[key] = System.currentTimeMillis() to if (success) "COMPLETED" else "FAILED"
        persistState(context)
    }

    // --- Persistent Task Checkpoint, Timeout & Cancellation ---

    fun startTask(goal: String, timeoutSeconds: Int = 120, context: Context? = null): TaskCheckpoint {
        val now = System.currentTimeMillis()
        val cp = TaskCheckpoint(
            taskId = "T${now % 100000}",
            goal = goal.trim(),
            status = "ACTIVE",
            stepIndex = 0,
            startedAtMs = now,
            timeoutMs = (timeoutSeconds.coerceIn(10, 900)) * 1000L,
            lastNote = "Started"
        )
        activeCheckpoint = cp
        recordTrace("TASK_START(${cp.taskId})", true, cp.goal, context)
        return cp
    }

    fun checkpointStep(note: String, context: Context? = null): String {
        val current = activeCheckpoint ?: return "No active task checkpoint."
        if (isTaskTimedOut()) {
            val timedOut = current.copy(status = "TIMED_OUT", lastNote = "Timed out before: $note")
            activeCheckpoint = timedOut
            persistState(context)
            return "[TIMED_OUT] Task ${timedOut.taskId} exceeded timeout (${timedOut.timeoutMs / 1000}s)."
        }
        val next = current.copy(stepIndex = current.stepIndex + 1, lastNote = note)
        activeCheckpoint = next
        recordTrace("TASK_STEP(${next.taskId}#${next.stepIndex})", true, note, context)
        return "[OK] Checkpoint ${next.taskId} step #${next.stepIndex}: $note"
    }

    fun completeTask(note: String, context: Context? = null): String {
        val current = activeCheckpoint ?: return "No active task to complete."
        activeCheckpoint = current.copy(status = "COMPLETED", lastNote = note)
        recordTrace("TASK_COMPLETE(${current.taskId})", true, note, context)
        return "[COMPLETED] Task ${current.taskId}: $note"
    }

    fun cancelTask(reason: String, context: Context? = null): String {
        val current = activeCheckpoint ?: return "No active task to cancel."
        activeCheckpoint = current.copy(status = "CANCELLED", lastNote = reason)
        recordTrace("TASK_CANCEL(${current.taskId})", false, reason, context)
        return "[CANCELLED] Task ${current.taskId}: $reason"
    }

    fun isTaskTimedOut(): Boolean {
        val cp = activeCheckpoint ?: return false
        if (cp.status != "ACTIVE") return false
        return (System.currentTimeMillis() - cp.startedAtMs) > cp.timeoutMs
    }

    fun getCheckpointStatus(context: Context? = null): String {
        ensureLoaded(context)
        val cp = activeCheckpoint ?: return "No task checkpoint recorded yet."
        val elapsedSec = ((System.currentTimeMillis() - cp.startedAtMs) / 1000L).coerceAtLeast(0L)
        return "Task ${cp.taskId} | Status: ${cp.status} | Step: #${cp.stepIndex} | Elapsed: ${elapsedSec}s/${cp.timeoutMs / 1000}s | Goal: ${cp.goal} | Last: ${cp.lastNote}"
    }

    fun recordTrace(action: String, verified: Boolean, detail: String, context: Context? = null) {
        recentTrace.add(TaskTraceEntry(System.currentTimeMillis(), action, verified, detail))
        while (recentTrace.size > MAX_TRACE_SIZE) {
            recentTrace.removeAt(0)
        }
        persistState(context)
    }

    fun getLastTraceSummary(limit: Int = 10, context: Context? = null): String {
        ensureLoaded(context)
        if (recentTrace.isEmpty()) return "Abhi koi recent execution trace nahi hai."
        return recentTrace.takeLast(limit).joinToString("\n") { entry ->
            val tag = if (entry.verified) "[VERIFIED]" else "[UNVERIFIED]"
            "$tag ${entry.action}: ${entry.detail}"
        }
    }

    private fun ensureLoaded(context: Context?) {
        if (stateLoaded || context == null) return
        synchronized(this) {
            if (stateLoaded) return
            try {
                val file = File(context.filesDir, STATE_FILE_NAME)
                if (file.exists()) {
                    val root = JSONObject(file.readText())
                    val traceArr = root.optJSONArray("trace") ?: JSONArray()
                    recentTrace.clear()
                    for (i in 0 until traceArr.length()) {
                        val obj = traceArr.getJSONObject(i)
                        recentTrace.add(
                            TaskTraceEntry(
                                timestampMs = obj.optLong("ts"),
                                action = obj.optString("action"),
                                verified = obj.optBoolean("verified"),
                                detail = obj.optString("detail")
                            )
                        )
                    }
                    val cpObj = root.optJSONObject("checkpoint")
                    if (cpObj != null) {
                        val rawStatus = cpObj.optString("status")
                        // Crash recovery: any task stuck in ACTIVE/EXECUTING after restart needs reconciliation
                        val safeStatus = if (rawStatus == "ACTIVE" || rawStatus == "EXECUTING") "NEEDS_RECONCILE" else rawStatus
                        activeCheckpoint = TaskCheckpoint(
                            taskId = cpObj.optString("taskId"),
                            goal = cpObj.optString("goal"),
                            status = safeStatus,
                            stepIndex = cpObj.optInt("stepIndex"),
                            startedAtMs = cpObj.optLong("startedAtMs"),
                            timeoutMs = cpObj.optLong("timeoutMs", 120_000L),
                            lastNote = if (safeStatus == "NEEDS_RECONCILE" && rawStatus != safeStatus) {
                                "Recovered after process restart — verify last step before retrying"
                            } else {
                                cpObj.optString("lastNote")
                            }
                        )
                    }
                    val ledgerObj = root.optJSONObject("ledger")
                    if (ledgerObj != null) {
                        val keys = ledgerObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val entry = ledgerObj.optJSONObject(k) ?: continue
                            val rawState = entry.optString("status")
                            val safeState = if (rawState == "EXECUTING") "NEEDS_RECONCILE" else rawState
                            recentActionLedger[k] = entry.optLong("ts") to safeState
                        }
                    }
                }
                AzaiCrypto.cleanupStaleTempFiles(context.filesDir)
            } catch (_: Exception) {}
            stateLoaded = true
        }
    }

    private fun persistState(context: Context?) {
        if (context == null) return
        try {
            val root = JSONObject()
            val traceArr = JSONArray()
            recentTrace.takeLast(MAX_TRACE_SIZE).forEach { e ->
                traceArr.put(
                    JSONObject()
                        .put("ts", e.timestampMs)
                        .put("action", e.action)
                        .put("verified", e.verified)
                        .put("detail", e.detail)
                )
            }
            root.put("trace", traceArr)
            activeCheckpoint?.let { cp ->
                root.put(
                    "checkpoint",
                    JSONObject()
                        .put("taskId", cp.taskId)
                        .put("goal", cp.goal)
                        .put("status", cp.status)
                        .put("stepIndex", cp.stepIndex)
                        .put("startedAtMs", cp.startedAtMs)
                        .put("timeoutMs", cp.timeoutMs)
                        .put("lastNote", cp.lastNote)
                )
            }
            val ledgerObj = JSONObject()
            recentActionLedger.entries.take(40).forEach { (k, v) ->
                ledgerObj.put(k, JSONObject().put("ts", v.first).put("status", v.second))
            }
            root.put("ledger", ledgerObj)
            val target = File(context.filesDir, STATE_FILE_NAME)
            AzaiCrypto.writeAtomicSync(target, root.toString())
        } catch (_: Exception) {}
    }

    // --- System Intelligence Telemetry ---

    fun getSystemHealthReport(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val availMb = mi.availMem / (1024L * 1024L)
        val totalMb = mi.totalMem / (1024L * 1024L)
        val usedPct = if (totalMb > 0) (((totalMb - availMb) * 100L) / totalMb) else 0L

        val bmIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bmIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bmIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val tempC = (bmIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val status = bmIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val netType = when {
            caps == null -> "OFFLINE"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "MOBILE_DATA"
            else -> "CONNECTED"
        }

        val cpuCores = Runtime.getRuntime().availableProcessors()
        val lowMem = if (mi.lowMemory) "LOW_MEM_WARNING" else "HEALTHY"
        val powerHint = if (pct in 0..20 && !charging) "BATTERY_SAVER_RECOMMENDED" else "NORMAL_BUDGET"

        return "System Health | Battery: $pct% (${if (charging) "Charging" else "Discharging"}, ${tempC}C) | RAM: ${availMb}MB free / ${totalMb}MB (${usedPct}% used, $lowMem) | CPU Cores: $cpuCores | Network: $netType | Policy: $powerHint"
    }

    /**
     * AZAI v13.1 Self-Diagnostic Engine:
     * Reports real device permissions, Keystore encryption status, backup integrity file,
     * battery restriction state, and last verified/failed automation.
     */
    fun runSelfDiagnostics(
        context: Context,
        hasGeminiKey: Boolean,
        wakeWordEnabled: Boolean,
        migrationStatus: String
    ): String {
        ensureLoaded(context)
        val accSvc = AzaiAccessibilityService.instance
        val accOk = accSvc != null
        val accRootLive = try { accSvc?.rootInActiveWindow != null } catch (_: Exception) { false }
        val staleTemps = AzaiCrypto.countStaleTempFiles(context.filesDir)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dndOk = nm.isNotificationPolicyAccessGranted

        val notifListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        val notifListenerOk = notifListeners.contains(context.packageName)

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val unrestrictedBattery = pm.isIgnoringBatteryOptimizations(context.packageName)

        val keystoreOk = AzaiCrypto.isKeystoreHealthy()

        val deviceBackup = File(context.filesDir, "azai_memories_backup.enc")
        val pwBackup = File(context.filesDir, "azai_memories_recovery.enc")
        val backupStatus = buildString {
            append(if (deviceBackup.exists()) "DEVICE_ENC=${deviceBackup.length()}B" else "DEVICE_ENC=NONE")
            append(", ")
            append(if (pwBackup.exists()) "CROSS_DEVICE_ENC=${pwBackup.length()}B" else "CROSS_DEVICE_ENC=NONE")
        }

        val lastOk = recentTrace.lastOrNull { it.verified }?.let { "${it.action} (${it.detail})" } ?: "None"
        val lastFail = recentTrace.lastOrNull { !it.verified }?.let { "${it.action} (${it.detail})" } ?: "None"

        return buildString {
            appendLine("AZAI v13.2 Self-Diagnostic Report")
            appendLine("- Gemini API Key: ${if (hasGeminiKey) "CONFIGURED (live API ping not run)" else "MISSING"}")
            appendLine("- Accessibility Service: ${if (accOk) "BOUND" else "OFF"} | Live Window Tree: ${if (accRootLive) "LIVE" else "UNAVAILABLE"}")
            appendLine("- Duplicate Actions Blocked: $blockedDuplicatesCount | Stale .tmp Files: $staleTemps")
            appendLine("- DND Policy Access: ${if (dndOk) "GRANTED" else "OFF"}")
            appendLine("- Notification Listener: ${if (notifListenerOk) "ACTIVE" else "OFF"}")
            appendLine("- Keystore AES-256-GCM: ${if (keystoreOk) "HEALTHY" else "ERROR"} (Migration: $migrationStatus)")
            appendLine("- Encrypted Backups: $backupStatus")
            appendLine("- Wake-Word Config: ${if (wakeWordEnabled) "ENABLED (Android SpeechRecognizer loop)" else "DISABLED"}")
            appendLine("- Battery Optimization: ${if (unrestrictedBattery) "UNRESTRICTED" else "RESTRICTED (may pause background wake)"}")
            appendLine("- Last Success: $lastOk")
            appendLine("- Last Failure: $lastFail")
            appendLine("- Active Task: ${getCheckpointStatus(context)}")
            append("- Telemetry: ${getSystemHealthReport(context)}")
        }
    }
}
