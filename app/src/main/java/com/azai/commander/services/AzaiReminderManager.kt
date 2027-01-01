package com.azai.commander.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AzaiReminderItem(
    val id: Int,
    val message: String,
    val triggerAtMs: Long,
    val createdAtMs: Long,
    val done: Boolean = false
)

object AzaiReminderManager {
    private const val PREFS_NAME = "azai_reminders_v15"
    private const val KEY_LIST = "reminders_json"

    private fun loadAll(context: Context): MutableList<AzaiReminderItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, "[]") ?: "[]"
        val out = mutableListOf<AzaiReminderItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    AzaiReminderItem(
                        id = o.optInt("id"),
                        message = o.optString("message"),
                        triggerAtMs = o.optLong("triggerAtMs"),
                        createdAtMs = o.optLong("createdAtMs"),
                        done = o.optBoolean("done", false)
                    )
                )
            }
        } catch (_: Exception) {}
        return out
    }

    private fun saveAll(context: Context, items: List<AzaiReminderItem>) {
        val arr = JSONArray()
        items.takeLast(40).forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("message", item.message)
                    .put("triggerAtMs", item.triggerAtMs)
                    .put("createdAtMs", item.createdAtMs)
                    .put("done", item.done)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
    }

    fun scheduleReminder(context: Context, delayMinutes: Int, message: String): String {
        val mins = delayMinutes.coerceIn(1, 1440 * 7)
        val cleanMsg = message.trim().ifBlank { "Scheduled reminder" }
        val now = System.currentTimeMillis()
        val triggerAt = now + mins * 60_000L
        val id = ((now % Int.MAX_VALUE).toInt()).let { if (it <= 0) 1001 else it }

        val items = loadAll(context)
        items.add(AzaiReminderItem(id = id, message = cleanMsg, triggerAtMs = triggerAt, createdAtMs = now, done = false))
        saveAll(context, items)

        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, AzaiReminderReceiver::class.java).apply {
                putExtra(AzaiReminderReceiver.EXTRA_REMINDER_ID, id)
                putExtra(AzaiReminderReceiver.EXTRA_REMINDER_MSG, cleanMsg)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: Exception) {}

        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(triggerAt))
        return "Reminder set kar diya: '$cleanMsg' ($mins min baad, $timeStr pe bol dunga)."
    }

    fun getActiveReminders(context: Context): List<AzaiReminderItem> {
        val now = System.currentTimeMillis()
        return loadAll(context).filter { !it.done && it.triggerAtMs > now }.sortedBy { it.triggerAtMs }
    }

    fun listActiveRemindersSummary(context: Context): String {
        val active = getActiveReminders(context)
        if (active.isEmpty()) return "Abhi koi active reminder scheduled nahi hai."
        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return active.joinToString("\n") { "- ${it.message} (${fmt.format(Date(it.triggerAtMs))})" }
    }

    fun cancelReminder(context: Context, keyword: String): String {
        val k = keyword.trim().lowercase()
        val items = loadAll(context)
        var removed = 0
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val updated = items.map { item ->
            if (!item.done && (k.isBlank() || item.message.lowercase().contains(k))) {
                removed++
                try {
                    val intent = Intent(context, AzaiReminderReceiver::class.java)
                    val pi = PendingIntent.getBroadcast(
                        context,
                        item.id,
                        intent,
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                    )
                    if (pi != null) am?.cancel(pi)
                } catch (_: Exception) {}
                item.copy(done = true)
            } else item
        }
        saveAll(context, updated)
        return if (removed > 0) "$removed reminder cancel kar diya." else "Is naam ka koi active reminder nahi mila."
    }

    fun markDone(context: Context, id: Int) {
        val items = loadAll(context).map { if (it.id == id) it.copy(done = true) else it }
        saveAll(context, items)
    }

    fun popExpiredReminders(context: Context): List<AzaiReminderItem> {
        val now = System.currentTimeMillis()
        val items = loadAll(context)
        val expired = items.filter { !it.done && it.triggerAtMs <= now }
        if (expired.isNotEmpty()) {
            val expiredIds = expired.map { it.id }.toSet()
            saveAll(context, items.map { if (it.id in expiredIds) it.copy(done = true) else it })
        }
        return expired
    }
}
