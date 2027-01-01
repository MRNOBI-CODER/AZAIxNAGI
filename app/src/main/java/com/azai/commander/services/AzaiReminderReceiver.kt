package com.azai.commander.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AzaiReminderReceiver : BroadcastReceiver() {
    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_MSG = "extra_reminder_msg"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        val msg = intent.getStringExtra(EXTRA_REMINDER_MSG) ?: "Scheduled reminder"
        if (id != -1) {
            AzaiReminderManager.markDone(context, id)
        }
        try {
            val svcIntent = Intent(context, AzaiCoreService::class.java).apply {
                action = AzaiCoreService.ACTION_TRIGGER_REMINDER
                putExtra(AzaiCoreService.EXTRA_TEXT, msg)
            }
            ContextCompat.startForegroundService(context, svcIntent)
        } catch (_: Exception) {}
    }
}
