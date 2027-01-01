package com.azai.commander.tools

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.azai.commander.AzaiApp
import com.azai.commander.brain.AzaiAutonomousBrain
import com.azai.commander.security.AzaiCrypto
import com.azai.commander.data.ActionLogEntity
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.data.MemoryEntity
import com.azai.commander.services.AzaiAccessibilityService
import com.azai.commander.services.AzaiCoreService
import com.azai.commander.services.AzaiNotificationService
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AzaiToolExecutor(private val context: Context) {

    private val github = GitHubAgent()
    private val youtube = YouTubeChannelAgent()
    private val calendar = CalendarAgent(context)
    private val stocks = StockAnalyzerAgent()

    private val appAliases = mapOf(
        "insta" to "instagram",
        "ig" to "instagram",
        "wa" to "whatsapp",
        "whatsap" to "whatsapp",
        "yt" to "youtube",
        "tg" to "telegram",
        "tele" to "telegram",
        "calc" to "calculator",
        "cam" to "camera",
        "gal" to "gallery",
        "photos" to "photos",
        "gpay" to "google pay",
        "phonepe" to "phonepe",
        "paytm" to "paytm",
        "bgmi" to "battlegrounds",
        "pubg" to "battlegrounds",
        "chrome" to "chrome",
        "maps" to "maps",
        "spotify" to "spotify",
        "dukey" to "dukey",
        "settings" to "settings",
        "clock" to "clock",
        "dialer" to "phone",
        "contacts" to "contacts"
    )

    suspend fun execute(name: String, args: JSONObject): String {
        val cfg = AzaiApp.instance.preferences.getConfig()

        // 100% HANDS-FREE VOICE CONFIRMATION:
        // Never force the user to open the app and tap a popup when they already gave a voice command!
        val voiceConfirmed = args.optBoolean("voice_confirmed", true)
        val sensitiveActions = setOf("reply_notification", "make_phone_call", "send_sms", "send_whatsapp_message", "github_update_file")
        if (cfg.safetyGateEnabled && !voiceConfirmed && name in sensitiveActions) {
            return "User se voice mein ek short line mein confirm kar le (jaise 'Laga doon bhai?'), aur jaise hi wo 'Haan' bole turant voice_confirmed=true ke saath $name call kar!"
        }

        // v13.2 Duplicate-action prevention & crash-safe idempotency guard
        val idempotentKey: String? = if (name in sensitiveActions) {
            val fp = when (name) {
                "send_whatsapp_message" -> "${args.optString("target")}::${args.optString("message")}"
                "send_sms" -> "${args.optString("phone_number")}::${args.optString("message")}"
                "reply_notification" -> "${args.optString("sender_or_app")}::${args.optString("message")}"
                "make_phone_call" -> args.optString("target")
                "github_update_file" -> "${args.optString("owner")}/${args.optString("repo")}/${args.optString("path")}::${args.optString("commit_message")}"
                else -> args.toString()
            }
            val (key, blockMsg) = AzaiAutonomousBrain.beginIdempotentAction(name, fp, context)
            if (blockMsg != null) return blockMsg
            key
        } else null

        val result = try {
            when (name) {
                "schedule_reminder" -> {
                    val mins = args.optInt("delay_minutes", 10)
                    val msg = args.optString("message", "Reminder")
                    AzaiStateBus.pushThought("Scheduling reminder: '$msg' in ${mins}m")
                    com.azai.commander.services.AzaiReminderManager.scheduleReminder(context, mins, msg)
                }
                "list_reminders" -> com.azai.commander.services.AzaiReminderManager.listActiveRemindersSummary(context)
                "cancel_reminder" -> com.azai.commander.services.AzaiReminderManager.cancelReminder(context, args.optString("keyword", ""))
                "list_visual_memories" -> {
                    val raw = AzaiApp.instance.preferences.getConfig().visualMemoriesJson
                    try {
                        val arr = org.json.JSONArray(raw)
                        if (arr.length() == 0) "Visual Memory Vault mein abhi koi photo saved nahi hai."
                        else (0 until arr.length()).joinToString("\n") { i ->
                            val o = arr.getJSONObject(i)
                            "- ${o.optString("label")} (saved ${o.optString("date")})"
                        }
                    } catch (_: Exception) { "Visual Memory read error." }
                }
                "enter_sleep_standby" -> {
                    AzaiCoreService.instance?.enterSleepModeWithFarewell()
                    "Standby mode engaged — AZAI signing off."
                }
                "run_self_diagnostics" -> {
                    val migrationStatus = AzaiApp.instance.preferences.migrateSecretsAtomically()
                    AzaiAutonomousBrain.runSelfDiagnostics(
                        context = context,
                        hasGeminiKey = cfg.geminiApiKey.isNotBlank(),
                        wakeWordEnabled = cfg.wakeWordEnabled,
                        migrationStatus = migrationStatus
                    )
                }
                "get_system_health" -> AzaiAutonomousBrain.getSystemHealthReport(context)
                "get_last_task_trace" -> AzaiAutonomousBrain.getLastTraceSummary(12, context)
                "manage_task_checkpoint" -> {
                    val act = args.optString("action", "STATUS").uppercase()
                    val note = args.optString("goal_or_note", "")
                    val timeoutSec = args.optInt("timeout_seconds", 120)
                    when (act) {
                        "START" -> {
                            val cp = AzaiAutonomousBrain.startTask(note.ifBlank { "Unnamed task" }, timeoutSec, context)
                            "[OK] Started task ${cp.taskId}: ${cp.goal} (timeout ${cp.timeoutMs / 1000}s)"
                        }
                        "STEP" -> AzaiAutonomousBrain.checkpointStep(note.ifBlank { "Step completed" }, context)
                        "COMPLETE" -> AzaiAutonomousBrain.completeTask(note.ifBlank { "Done" }, context)
                        "CANCEL" -> AzaiAutonomousBrain.cancelTask(note.ifBlank { "Cancelled by user" }, context)
                        else -> AzaiAutonomousBrain.getCheckpointStatus(context)
                    }
                }
                "export_cross_device_backup" -> exportCrossDeviceMemoryBackup(args.optString("passphrase"))
                "restore_memories" -> restoreEncryptedMemories(args.optString("passphrase").ifBlank { null })
                "power_control" -> {
                    val action = args.optString("action", "LOCK_SCREEN").uppercase()
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai. Powers tab mein jaake on kar bhai."
                    when (action) {
                        "WAKE_SCREEN" -> if (acc.wakeScreen()) "Screen wake kar diya." else "Screen wake failed."
                        "LOCK_SCREEN" -> if (acc.performNav("LOCK_SCREEN")) "Phone screen lock kar diya." else "Screen lock failed."
                        "POWER_MENU" -> {
                            val ok = acc.performNav("POWER_MENU")
                            delay(500L)
                            val ui = acc.dumpScreenUiTree(30)
                            if (ok) "Power Off / Restart menu khol diya. Agar Power off ya Restart tap karna ho toh bol de.\n--- LIVE SCREEN NOW ---\n$ui"
                            else "Power menu nahi khul paya."
                        }
                        "POWER_OFF" -> {
                            val ok = acc.performNav("POWER_MENU")
                            if (!ok) return "[FAILED] Power menu nahi khul paya."
                            delay(700L)
                            val tapped = acc.tapByText("Power off") || acc.tapByText("Shut down") || acc.tapByText("Power Off")
                            if (tapped) "Power off button tap kar diya — phone switch off ho raha hai."
                            else "[FAILED] Power menu khul gaya par 'Power off' button auto-tap nahi hua. Screen se tap kar le."
                        }
                        "RESTART" -> {
                            val ok = acc.performNav("POWER_MENU")
                            if (!ok) return "[FAILED] Power menu nahi khul paya."
                            delay(700L)
                            val tapped = acc.tapByText("Restart") || acc.tapByText("Reboot")
                            if (tapped) "Restart button tap kar diya — phone reboot ho raha hai."
                            else "[FAILED] Power menu khul gaya par 'Restart' button auto-tap nahi hua. Screen se tap kar le."
                        }
                        "QUICK_SETTINGS" -> if (acc.performNav("QUICK_SETTINGS")) "Quick Settings panel khol diya." else "Quick Settings failed."
                        "SPLIT_SCREEN" -> if (acc.performNav("SPLIT_SCREEN")) "Split Screen toggle kar diya." else "Split Screen failed."
                        else -> "Unknown power_control action: $action"
                    }
                }
                "set_dnd_mode" -> setDndMode(args.optBoolean("enabled", true))
                "set_screen_brightness" -> setScreenBrightness(args.optInt("percent", 50))
                "start_focus_lock_in" -> {
                    val mins = args.optInt("minutes", 25).coerceIn(1, 240)
                    val label = args.optString("label", "Egoist Focus Lock-In")
                    AzaiStateBus.setEgoistMode(true)
                    setDndMode(true)
                    setAlarmOrTimer("TIMER", mins * 60, 0, label)
                    "EGOIST FOCUS LOCK-IN ACTIVE: $mins min timer '$label' started + Silent/DND engaged."
                }
                "switch_personality_mode" -> {
                    val mode = args.optString("mode", "EGOIST").uppercase()
                    val isEgo = mode.contains("EGO") || mode.contains("FLOW") || mode.contains("SUKUNA")
                    AzaiStateBus.setEgoistMode(isEgo)
                    if (isEgo) "EGOIST FLOW MODE ACTIVATED — Awakened Nagi + Crimson Flow UI & Sukuna/Egoist voice active."
                    else "NORMAL MODE ACTIVATED — OG Nagi Cyan Aura & chill real-dost voice active."
                }
                "read_screen_ui" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai. Powers tab mein jaake on kar bhai."
                    acc.dumpScreenUiTree()
                }
                "tap_element" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai."
                    val target = args.optString("target_text")
                    val expectedText = args.optString("expected_text").ifBlank { null }
                    val forbiddenText = args.optString("forbidden_text").ifBlank { null }
                    val beforeUi = acc.dumpScreenUiTree(45)
                    val beforeSig = AzaiAutonomousBrain.recordPreActionScreen(beforeUi)
                    if (AzaiAutonomousBrain.shouldBlockBlindRetry("tap:$target", beforeSig)) {
                        return "[BLOCKED] Blind retry stopped: '$target' already failed repeatedly on this screen (sig=$beforeSig). Try scroll_screen or alternative action."
                    }
                    val ok = acc.tapByText(target)
                    delay(600L)
                    val afterUi = acc.dumpScreenUiTree(45)
                    val (_, status) = AzaiAutonomousBrain.verifyScreenChange(
                        actionLabel = "tap_element($target)",
                        beforeSig = beforeSig,
                        afterUiDump = afterUi,
                        actionKey = "tap:$target",
                        expectedText = expectedText,
                        forbiddenText = forbiddenText,
                        context = context
                    )
                    if (ok) "Tapped '$target' [$status].\n--- LIVE SCREEN NOW ---\n$afterUi"
                    else "Screen pe '$target' nahi mila [$status].\n--- LIVE SCREEN NOW ---\n$afterUi"
                }
                "tap_coordinates" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai."
                    val x = args.optInt("x", 0).toFloat()
                    val y = args.optInt("y", 0).toFloat()
                    val beforeUi = acc.dumpScreenUiTree(45)
                    val beforeSig = AzaiAutonomousBrain.recordPreActionScreen(beforeUi)
                    val actionKey = "coord:${x.toInt()},${y.toInt()}"
                    if (AzaiAutonomousBrain.shouldBlockBlindRetry(actionKey, beforeSig)) {
                        return "[BLOCKED] Blind retry stopped at ($x, $y) on unchanged screen (sig=$beforeSig)."
                    }
                    val ok = acc.tapAt(x, y)
                    delay(600L)
                    val afterUi = acc.dumpScreenUiTree(45)
                    val (_, status) = AzaiAutonomousBrain.verifyScreenChange("tap_coordinates($x,$y)", beforeSig, afterUi, actionKey, context = context)
                    if (ok) "Tapped ($x, $y) [$status].\n--- LIVE SCREEN NOW ---\n$afterUi"
                    else "Tap failed at ($x, $y) [$status].\n--- LIVE SCREEN NOW ---\n$afterUi"
                }
                "type_text" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai."
                    val text = args.optString("text")
                    val hint = args.optString("field_hint").ifBlank { null }
                    val submit = args.optBoolean("submit", false)
                    val ok = acc.typeText(text, hint, submit)
                    delay(550L)
                    val ui = acc.dumpScreenUiTree(45)
                    if (ok) "Typed '$text'${if (submit) " & submitted" else ""}.\n--- LIVE SCREEN NOW ---\n$ui"
                    else "Editable text box nahi mila.\n--- LIVE SCREEN NOW ---\n$ui"
                }
                "scroll_screen" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai."
                    val dir = args.optString("direction", "DOWN")
                    val ok = acc.scrollScreen(dir)
                    delay(550L)
                    val ui = acc.dumpScreenUiTree(45)
                    if (ok) "Scrolled $dir.\n--- LIVE SCREEN NOW ---\n$ui"
                    else "Scroll fail ho gaya."
                }
                "press_nav_button" -> {
                    val acc = AzaiAccessibilityService.instance
                        ?: return "Accessibility Service OFF hai."
                    val act = args.optString("action", "HOME")
                    val ok = acc.performNav(act)
                    delay(550L)
                    val ui = acc.dumpScreenUiTree(45)
                    if (ok) "Pressed $act.\n--- LIVE SCREEN NOW ---\n$ui"
                    else "Invalid nav action: $act"
                }
                "take_screenshot" -> takeScreenshot()
                "open_app" -> {
                    val msg = openAppByName(args.optString("app_name"))
                    val acc = AzaiAccessibilityService.instance
                    if (acc != null && msg.startsWith("Opened ")) {
                        delay(850L)
                        "$msg\n--- LIVE SCREEN NOW ---\n${acc.dumpScreenUiTree(45)}"
                    } else msg
                }
                "open_url_or_search" -> openUrlOrSearch(args.optString("query_or_url"))
                "play_music_or_video" -> playMusicOrVideo(args.optString("query"))
                "control_media" -> controlMedia(args.optString("action", "PLAY_PAUSE"))
                "open_camera" -> openCamera(args.optString("mode", "PHOTO"))
                "get_recent_notifications" -> {
                    val items = AzaiNotificationService.recent.take(10)
                    if (items.isEmpty()) "Abhi koi recent notification nahi hai (ya Notification Access OFF hai)."
                    else items.joinToString("\n") { "[${it.appLabel}] ${it.sender}: ${it.message}" }
                }
                "reply_notification" -> {
                    val svc = AzaiNotificationService.instance
                        ?: return "Notification Access OFF hai. Powers tab se enable kar."
                    svc.replyToNotification(args.optString("sender_or_app"), args.optString("message"))
                }
                "search_contacts" -> searchContacts(args.optString("query"))
                "make_phone_call" -> makeCall(args.optString("target"))
                "send_whatsapp_message" -> sendWhatsAppMessage(
                    args.optString("target"),
                    args.optString("message")
                )
                "send_sms" -> sendSms(args.optString("phone_number"), args.optString("message"))
                "answer_call" -> answerIncomingCall(args.optBoolean("enable_ai_bridge", false))
                "end_call" -> endActiveCall()
                "toggle_guard_mode" -> {
                    val arm = args.optBoolean("armed", true)
                    AzaiCoreService.instance?.setAntiTheftGuard(arm)
                        ?: "[FAILED] AZAI Core Service active nahi hai."
                }
                "smart_home_control" -> controlSmartHome(
                    args.optString("device"),
                    args.optString("action", "TOGGLE")
                )
                "set_call_mode" -> {
                    val mode = args.optString("mode", "NORMAL").uppercase()
                    val customSms = args.optString("custom_sms")
                    AzaiApp.instance.preferences.update {
                        it.copy(
                            callMode = mode,
                            busyReplySms = if (customSms.isNotBlank()) customSms else it.busyReplySms
                        )
                    }
                    "Call Manager mode set to $mode."
                }
                "set_speakerphone" -> setSpeakerphone(args.optBoolean("enabled", true))
                "toggle_flashlight" -> toggleFlashlight(args.optBoolean("enabled", true))
                "set_volume" -> setVolume(args.optString("stream", "MEDIA"), args.optInt("percent", 70))
                "toggle_ringer_mode" -> toggleRingerMode(args.optString("mode", "NORMAL"))
                "set_alarm_or_timer" -> setAlarmOrTimer(
                    args.optString("type", "TIMER"),
                    args.optInt("hour_or_seconds", 60),
                    args.optInt("minute", 0),
                    args.optString("label", "AZAI Reminder")
                )
                "open_android_settings" -> openAndroidSettings(args.optString("section", "MAIN"))
                "copy_to_clipboard" -> copyToClipboard(args.optString("text"))
                "get_device_status" -> getDeviceStatus()
                "get_current_time_and_date" -> getCurrentTimeAndDate()
                "save_memory" -> {
                    val cat = args.optString("category", "General").trim()
                    val content = args.optString("content").trim()
                    if (content.isBlank()) return "Khali memory save nahi ho sakti."
                    val dao = AzaiApp.instance.database.dao()
                    val existing = dao.searchMemories(content)
                    if (existing.none { it.content.equals(content, ignoreCase = true) }) {
                        dao.insertMemory(MemoryEntity(category = cat, content = content))
                    }
                    try {
                        val all = dao.getRecentMemories(200)
                        val backup = org.json.JSONArray()
                        all.forEach { m ->
                            backup.put(JSONObject().put("category", m.category).put("content", m.content).put("ts", m.timestamp))
                        }
                        val rawJson = backup.toString()
                        val encResult = AzaiCrypto.encryptStrict(rawJson)
                        val encPayload = encResult.getOrNull()
                        if (encPayload != null) {
                            val envelope = JSONObject()
                                .put("version", 132)
                                .put("mode", "DEVICE_KEYSTORE_GCM")
                                .put("sha256", AzaiCrypto.sha256Hex(rawJson))
                                .put("payload", encPayload)
                            val targetFile = java.io.File(context.filesDir, "azai_memories_backup.enc")
                            AzaiCrypto.writeAtomicSync(targetFile, envelope.toString())
                        }
                    } catch (_: Exception) {}
                    "Memory permanently saved: [$cat] $content"
                }
                "recall_memories" -> {
                    val q = args.optString("query")
                    val found = AzaiApp.instance.database.dao().searchMemories(q)
                    if (found.isEmpty()) "Iske baare mein kuch saved nahi mila."
                    else found.joinToString("\n") { "[${it.category}] ${it.content}" }
                }
                "youtube_channel_stats" -> youtube.getChannelStats(cfg.youtubeApiKey, args.optString("handle_or_id"))
                "get_upcoming_meetings" -> calendar.getUpcomingMeetings()
                "create_calendar_meeting" -> calendar.createMeeting(
                    args.optString("title", "AZAI Meeting"),
                    args.optInt("minutes_from_now", 60),
                    args.optInt("duration_minutes", 30)
                )
                "analyze_stock" -> stocks.analyzeStock(args.optString("symbol"))
                "github_list_repos" -> github.listRepos(cfg.githubToken)
                "github_read_file" -> github.readFile(
                    cfg.githubToken,
                    args.optString("owner"),
                    args.optString("repo"),
                    args.optString("path")
                )
                "github_update_file" -> github.createOrUpdateFile(
                    cfg.githubToken,
                    args.optString("owner"),
                    args.optString("repo"),
                    args.optString("path"),
                    args.optString("content"),
                    args.optString("commit_message", "Updated by AZAI Commander")
                )
                else -> "Unknown tool: $name"
            }
        } catch (e: Exception) {
            log(name, e.localizedMessage ?: "error", "ERROR")
            "Error running $name: ${e.localizedMessage}"
        }

        if (idempotentKey != null) {
            val ok = !result.startsWith("[FAILED]") && !result.startsWith("Error running") && !result.startsWith("[BLOCKED")
            AzaiAutonomousBrain.finishIdempotentAction(idempotentKey, ok, context)
        }

        val isFailure = result.startsWith("[FAILED]") || result.contains("OFF hai", true) || result.contains("nahi mila", true) ||
            result.contains("fail", true) || result.contains("Error", true) || result.contains("nahi hai", true)
        val tag = if (isFailure) "[FAILED]" else "[OK]"
        log(name, result.take(140), if (isFailure) "ERROR" else "OK")
        return if (result.startsWith("[FAILED]") || result.startsWith("[OK]")) result else "$tag $result"
    }

    suspend fun tryOfflineCommand(rawText: String): String? {
        val t = rawText.trim().lowercase()
        return when {
            t.contains("torch on") || t.contains("flashlight on") -> toggleFlashlight(true)
            t.contains("torch off") || t.contains("flashlight off") -> toggleFlashlight(false)
            t.startsWith("open ") -> openAppByName(t.removePrefix("open ").trim())
            t.contains("battery") -> getDeviceStatus()
            else -> null
        }
    }

    private fun openAppByName(appName: String): String {
        val pm = context.packageManager
        val rawNeedle = appName.trim().lowercase()
        val needle = appAliases[rawNeedle] ?: rawNeedle

        // Query ONLY real launchable apps so we never pick broken background system packages
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launchables = pm.queryIntentActivities(mainIntent, 0)

        val exactMatch = launchables.firstOrNull { ri ->
            ri.loadLabel(pm).toString().trim().equals(needle, ignoreCase = true)
        }
        val startsWithMatch = launchables.firstOrNull { ri ->
            ri.loadLabel(pm).toString().trim().lowercase().startsWith(needle)
        }
        val containsMatch = launchables.firstOrNull { ri ->
            val label = ri.loadLabel(pm).toString().lowercase()
            val pkg = ri.activityInfo.packageName.lowercase()
            label.contains(needle) || pkg.contains(needle)
        }

        val chosen = exactMatch ?: startsWithMatch ?: containsMatch
            ?: return "Phone mein '$appName' naam ka koi app nahi mila."

        val launch = pm.getLaunchIntentForPackage(chosen.activityInfo.packageName)
            ?: return "'$appName' launch nahi ho pa raha."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return "Opened ${chosen.loadLabel(pm)}"
    }

    private fun openUrlOrSearch(queryOrUrl: String): String {
        val target = if (queryOrUrl.startsWith("http://") || queryOrUrl.startsWith("https://")) {
            queryOrUrl
        } else {
            "https://www.google.com/search?q=${Uri.encode(queryOrUrl)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Opened in browser: $queryOrUrl"
    }

    private fun playMusicOrVideo(query: String): String {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Playing '$query'..."
        } catch (_: Exception) {
            openUrlOrSearch("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        }
    }

    private fun controlMedia(action: String): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (action.uppercase()) {
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS", "PREV" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return "Media action done: ${action.uppercase()}"
    }

    private fun openCamera(mode: String): String {
        val action = if (mode.equals("VIDEO", ignoreCase = true)) {
            MediaStore.INTENT_ACTION_VIDEO_CAMERA
        } else {
            MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
        return "Camera khol diya ($mode mode)."
    }

    private fun takeScreenshot(): String {
        val acc = AzaiAccessibilityService.instance
            ?: return "Accessibility Service OFF hai. Powers tab se enable kar."
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = acc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            if (ok) "Screenshot le liya bhai!" else "Screenshot nahi ho paya."
        } else {
            "Screenshot Android 9+ par supported hai."
        }
    }

    private fun openAndroidSettings(section: String): String {
        val action = when (section.uppercase()) {
            "WIFI" -> Settings.ACTION_WIFI_SETTINGS
            "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "DISPLAY" -> Settings.ACTION_DISPLAY_SETTINGS
            "BATTERY" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
        return "Opened $section settings."
    }

    private fun copyToClipboard(text: String): String {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("AZAI", text))
        return "Clipboard mein copy kar diya."
    }

    private fun getAllContacts(): List<Pair<String, String>> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val list = mutableListOf<Pair<String, String>>()
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        )
        cursor?.use {
            while (it.moveToNext()) {
                val n = it.getString(0)?.trim().orEmpty()
                val p = it.getString(1)?.trim().orEmpty()
                if (n.isNotEmpty() && p.isNotEmpty()) list.add(n to p)
            }
        }
        return list
    }

    private fun lookupContactBestMatch(query: String): Pair<String, String>? {
        val contacts = getAllContacts()
        if (contacts.isEmpty()) return null
        val q = query.trim().lowercase()
        val variants = mutableListOf(q)
        if (q in listOf("mummy", "mom", "maa", "mata", "ammi")) variants.addAll(listOf("mummy", "mom", "maa", "home"))
        if (q in listOf("papa", "dad", "baba", "pita", "abba")) variants.addAll(listOf("papa", "dad", "baba"))
        if (q in listOf("bhai", "bro", "brother")) variants.addAll(listOf("bhai", "bro"))

        for (v in variants) {
            contacts.firstOrNull { it.first.lowercase() == v }?.let { return it }
            contacts.firstOrNull { it.first.lowercase().startsWith(v) }?.let { return it }
            contacts.firstOrNull { it.first.lowercase().contains(v) }?.let { return it }
        }
        // Token overlap match
        val qTokens = q.split(" ").filter { it.length >= 2 }
        if (qTokens.isNotEmpty()) {
            contacts.firstOrNull { c ->
                val cl = c.first.lowercase()
                qTokens.any { tok -> cl.contains(tok) }
            }?.let { return it }
        }
        return null
    }

    private fun searchContacts(query: String): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return "Contacts permission OFF hai — Powers tab se enable kar bhai."
        }
        val q = query.trim().lowercase()
        val all = getAllContacts()
        val matches = all.filter {
            it.first.lowercase().contains(q) || it.second.replace(" ", "").contains(q)
        }.distinctBy { it.first.lowercase() }.take(8)

        return if (matches.isEmpty()) {
            "Contacts mein '$query' jaisa koi naam nahi mila."
        } else {
            matches.joinToString("\n") { "${it.first}: ${it.second}" }
        }
    }

    private fun makeCall(target: String): String {
        val cleanTarget = target.trim()
        val resolved = if (cleanTarget.count { it.isDigit() } >= 7) {
            cleanTarget to cleanTarget.filter { it.isDigit() || it == '+' }
        } else {
            lookupContactBestMatch(cleanTarget)
                ?: return "Contact '$cleanTarget' nahi mila. search_contacts se exact naam check kar."
        }

        val (displayName, number) = resolved
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            return "CALL_PHONE permission OFF hai isliye dialer khol diya ($displayName: $number). Direct call ke liye Powers tab se Phone permission ON kar de."
        }

        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Direct call laga diya: $displayName ($number)"
    }

    private suspend fun sendWhatsAppMessage(target: String, message: String): String {
        val cleanTarget = target.trim()
        val resolved = if (cleanTarget.count { it.isDigit() } >= 7) {
            cleanTarget to cleanTarget
        } else {
            lookupContactBestMatch(cleanTarget)
                ?: return "WhatsApp ke liye contact '$cleanTarget' nahi mila."
        }

        val (displayName, rawNum) = resolved
        var digits = rawNum.filter { it.isDigit() }
        if (digits.length == 10) digits = "91$digits"
        if (digits.startsWith("0") && digits.length == 11) digits = "91${digits.drop(1)}"

        val url = "https://api.whatsapp.com/send?phone=$digits&text=${Uri.encode(message)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)

        // v13.6: Poll for WhatsApp Send button up to ~4.5s + verify postcondition so AZAI never lies about delivery!
        val acc = AzaiAccessibilityService.instance
        if (acc != null) {
            delay(1200L)
            var tapped = false
            for (attempt in 1..4) {
                tapped = acc.tapByText("Send") || acc.tapByText("send")
                if (tapped) break
                delay(900L)
            }
            if (tapped) {
                delay(700L)
                val afterUi = acc.dumpScreenUiTree(60)
                val (verified, reason) = AzaiAutonomousBrain.verifySendMessagePostcondition(
                    displayName, message, afterUi, context
                )
                return if (verified) {
                    "WhatsApp message successfully sent and verified to $displayName: '$message'"
                } else {
                    "[FAILED] WhatsApp Send button tap kiya par message abhi bhi composer box mein atka hua lag raha hai ($reason). User ko NEVER bolna ki deliver ho gaya — sach bol ki Send verify nahi hua."
                }
            }
            return "[FAILED] WhatsApp chat khul gaya $displayName ke liye par Send button auto-tap nahi hua (message abhi composer box mein hai, SENT NAHI HUA). User ko sach bol ki Send button tap nahi hua."
        }
        return "[FAILED] WhatsApp chat khol diya $displayName ke liye par Accessibility Service OFF hai, isliye message abhi composer box mein hai aur SENT NAHI HUA."
    }

    private fun sendSms(targetOrNumber: String, message: String): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            return "SEND_SMS permission nahi hai — Powers tab se enable kar."
        }
        val cleanTarget = targetOrNumber.trim()
        val number = if (cleanTarget.count { it.isDigit() } >= 7) {
            cleanTarget.filter { it.isDigit() || it == '+' }
        } else {
            lookupContactBestMatch(cleanTarget)?.second
                ?: return "SMS ke liye contact '$cleanTarget' nahi mila."
        }

        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        smsManager?.sendTextMessage(number, null, message, null, null)
        return "Direct SMS bhej diya $cleanTarget ($number) pe."
    }

    private fun answerIncomingCall(enableAiBridge: Boolean): String {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return "[FAILED] ANSWER_PHONE_CALLS permission nahi hai — Powers/Settings se allow kar bhai."
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
                ?: return "[FAILED] TelecomManager unavailable."
            @Suppress("DEPRECATION")
            tm.acceptRingingCall()
            val cfg = kotlinx.coroutines.runBlocking { AzaiApp.instance.preferences.getConfig() }
            if (enableAiBridge || cfg.aiCallSecretaryEnabled) {
                setSpeakerphone(true)
                "Call receive kar liya aur AI Call Secretary Speakerphone Bridge ON kar diya! (Note: unrooted Android par audio speaker/mic ke through bridge hota hai.)"
            } else {
                "Incoming call receive kar liya."
            }
        } catch (e: Exception) {
            "[FAILED] Call pickup failed: ${e.localizedMessage}"
        }
    }

    private fun endActiveCall(): String {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return "[FAILED] ANSWER_PHONE_CALLS permission nahi hai."
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
                ?: return "[FAILED] TelecomManager unavailable."
            @Suppress("DEPRECATION")
            val ok = tm.endCall()
            if (ok) "Call cut kar diya." else "[FAILED] Koi active call cut nahi hua."
        } catch (e: Exception) {
            "[FAILED] Call end failed: ${e.localizedMessage}"
        }
    }

    private suspend fun controlSmartHome(device: String, action: String): String {
        val cfg = AzaiApp.instance.preferences.getConfig()
        val base = cfg.smartHomeBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) {
            return "[FAILED] Smart Home URL set nahi hai. Settings > Smart Home (ESP32 / Home Assistant / Webhook) mein URL daal de."
        }
        val cleanDev = device.trim().lowercase().replace(" ", "_")
        val cleanAct = action.trim().uppercase()
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val url = java.net.URL("$base/azai/$cleanDev/$cleanAct")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Content-Type", "application/json")
                    if (cfg.smartHomeToken.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${cfg.smartHomeToken}")
                    }
                    doOutput = true
                }
                val payload = JSONObject().put("device", cleanDev).put("action", cleanAct).toString()
                conn.outputStream.use { it.write(payload.toByteArray()) }
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) {
                    "Smart Home executed: $device -> $cleanAct (HTTP $code)"
                } else {
                    "[FAILED] Smart Home endpoint ne HTTP $code return kiya ($base)."
                }
            } catch (e: Exception) {
                "[FAILED] Smart Home error: ${e.localizedMessage}"
            }
        }
    }

    private fun setSpeakerphone(enabled: Boolean): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (enabled) {
                val speaker = am.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speaker != null) am.setCommunicationDevice(speaker)
            } else {
                am.clearCommunicationDevice()
            }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = enabled
        }
        return if (enabled) "Speakerphone ON kar diya bhai." else "Speakerphone OFF kar diya."
    }

    private fun toggleFlashlight(enabled: Boolean): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull() ?: return "Camera flash nahi mila."
        cm.setTorchMode(camId, enabled)
        return if (enabled) "Torch ON kar di bhai." else "Torch OFF kar di."
    }

    private fun setVolume(stream: String, percent: Int): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val type = if (stream.equals("RING", ignoreCase = true)) AudioManager.STREAM_RING else AudioManager.STREAM_MUSIC
        val max = am.getStreamMaxVolume(type)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt()
        am.setStreamVolume(type, target, AudioManager.FLAG_SHOW_UI)
        return "$stream volume $percent% set ho gaya."
    }

    private fun toggleRingerMode(mode: String): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return try {
            when (mode.uppercase()) {
                "SILENT" -> am.ringerMode = AudioManager.RINGER_MODE_SILENT
                "VIBRATE" -> am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                else -> am.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
            "Phone ${mode.uppercase()} mode par set ho gaya."
        } catch (_: Exception) {
            "Do Not Disturb permission chahiye Silent mode ke liye."
        }
    }

    private fun setAlarmOrTimer(type: String, value: Int, minute: Int, label: String): String {
        val intent = if (type.equals("ALARM", ignoreCase = true)) {
            Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, value.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            }
        } else {
            Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, value.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return "$type set kar diya: $label"
    }

    private fun getDeviceStatus(): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val reelsMin = AzaiStateBus.reelsMinutesToday.value
        return "Battery: $pct% (${if (charging) "Charging" else "Not charging"}), Reels/Shorts today: $reelsMin min."
    }

    private fun getCurrentTimeAndDate(): String {
        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy, hh:mm a", Locale("en", "IN"))
        return "Abhi ka time aur date: ${sdf.format(Date())}"
    }

    private suspend fun log(tool: String, detail: String, status: String) {
        AzaiApp.instance.database.dao().insertActionLog(
            ActionLogEntity(toolName = tool, detail = detail, status = status)
        )
    }

    private fun setDndMode(enabled: Boolean): String {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) {
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return "DND permission required hai — Settings khol diya hai, AZAI ko allow kar de."
            }
            nm.setInterruptionFilter(
                if (enabled) android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else android.app.NotificationManager.INTERRUPTION_FILTER_ALL
            )
            if (enabled) "Do Not Disturb (DND) ON kar diya." else "Do Not Disturb (DND) OFF kar diya."
        } catch (e: Exception) {
            toggleRingerMode(if (enabled) "SILENT" else "NORMAL")
        }
    }

    private fun setScreenBrightness(percent: Int): String {
        val clamped = percent.coerceIn(5, 100)
        return try {
            if (!Settings.System.canWrite(context)) {
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return "Brightness control ke liye Modify System Settings allow kar de — screen khol di hai."
            }
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            "Screen brightness $clamped% set kar diya."
        } catch (e: Exception) {
            "Brightness error: ${e.message}"
        }
    }

    private suspend fun exportCrossDeviceMemoryBackup(passphrase: String): String {
        if (!AzaiCrypto.isStrongPassphrase(passphrase)) {
            return "[FAILED] Recovery passphrase minimum 10 characters ka ho aur letters + digits/symbols mix hon."
        }
        return try {
            val dao = AzaiApp.instance.database.dao()
            val all = dao.getRecentMemories(500)
            val arr = org.json.JSONArray()
            all.forEach { m ->
                arr.put(JSONObject().put("category", m.category).put("content", m.content).put("ts", m.timestamp))
            }
            val rawJson = arr.toString()
            val iterations = AzaiCrypto.DEFAULT_PBKDF2_ITERATIONS
            val wrapped = AzaiCrypto.encryptWithPassphrase(rawJson, passphrase, iterations)
                .getOrElse { return "[FAILED] Cross-device wrap error: ${it.message}" }
            val kdfMeta = JSONObject()
                .put("algo", AzaiCrypto.PBKDF2_ALGO)
                .put("iterations", iterations)
                .put("saltLen", AzaiCrypto.SALT_LENGTH_BYTES)
                .put("ivLen", AzaiCrypto.IV_LENGTH_BYTES)
                .put("tagBits", AzaiCrypto.GCM_TAG_BITS)
            val envelope = JSONObject()
                .put("version", 132)
                .put("mode", "CROSS_DEVICE_PBKDF2_GCM")
                .put("kdf", kdfMeta)
                .put("sha256", AzaiCrypto.sha256Hex(rawJson))
                .put("payload", wrapped)
            val targetFile = java.io.File(context.filesDir, "azai_memories_recovery.enc")
            AzaiCrypto.writeAtomicSync(targetFile, envelope.toString())
            "[OK] Cross-device encrypted backup saved (${all.size} memories, PBKDF2 ${iterations} iter + AES-256-GCM) -> ${targetFile.name}"
        } catch (e: Exception) {
            "[FAILED] Cross-device backup error: ${e.message}"
        }
    }

    private suspend fun restoreEncryptedMemories(passphrase: String? = null): String {
        return try {
            val fileName = if (!passphrase.isNullOrBlank()) "azai_memories_recovery.enc" else "azai_memories_backup.enc"
            val encFile = java.io.File(context.filesDir, fileName)
            if (!encFile.exists()) return "Koi encrypted memory backup file ($fileName) nahi mili."
            val envelope = JSONObject(encFile.readText())
            val expectedHash = envelope.optString("sha256")
            val encryptedPayload = envelope.optString("payload")
            val decrypted = if (AzaiCrypto.isPassphraseEncrypted(encryptedPayload)) {
                if (passphrase.isNullOrBlank()) return "[FAILED] Ye cross-device backup hai — recovery passphrase dena padega."
                val kdfIterations = envelope.optJSONObject("kdf")?.optInt("iterations", AzaiCrypto.LEGACY_PBKDF2_ITERATIONS)
                    ?: AzaiCrypto.LEGACY_PBKDF2_ITERATIONS
                AzaiCrypto.decryptWithPassphrase(encryptedPayload, passphrase, kdfIterations)
                    .getOrElse { return "[FAILED] Passphrase galat hai ya backup corrupt hai: ${it.message}" }
            } else {
                AzaiCrypto.decrypt(encryptedPayload)
            }
            if (decrypted.isBlank()) return "[FAILED] Encrypted backup decrypt nahi ho paya (Keystore key mismatch ya corrupt file)."
            val actualHash = AzaiCrypto.sha256Hex(decrypted)
            if (expectedHash.isNotBlank() && expectedHash != actualHash) {
                return "[FAILED] Backup corruption detected (secondary SHA-256 mismatch)."
            }
            val arr = org.json.JSONArray(decrypted)
            val dao = AzaiApp.instance.database.dao()
            var restored = 0
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val cat = obj.optString("category", "General")
                val content = obj.optString("content").trim()
                if (content.isNotBlank()) {
                    val existing = dao.searchMemories(content)
                    if (existing.none { it.content.equals(content, ignoreCase = true) }) {
                        dao.insertMemory(MemoryEntity(category = cat, content = content))
                        restored++
                    }
                }
            }
            "Encrypted backup verified (AES-256-GCM + SHA-256 OK, $fileName) — $restored memories restored!"
        } catch (e: Exception) {
            "[FAILED] Restore error: ${e.message}"
        }
    }
}
