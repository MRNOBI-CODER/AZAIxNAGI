package com.azai.commander.services

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val message: String,
    val timestamp: Long,
    val replyAction: Notification.Action?
)

/**
 * AZAI Notification Whisperer:
 * Captures incoming WhatsApp/Telegram/SMS/Instagram messages and enables direct RemoteInput replies.
 */
class AzaiNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val replyAction = notif.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true
        }

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            sbn.packageName
        }

        recent.removeAll { it.key == sbn.key }
        recent.add(
            0,
            CapturedNotification(
                key = sbn.key,
                packageName = sbn.packageName,
                appLabel = appLabel,
                sender = title.ifBlank { appLabel },
                message = text,
                timestamp = sbn.postTime,
                replyAction = replyAction
            )
        )
        while (recent.size > 30) recent.removeAt(recent.lastIndex)
    }

    fun replyToNotification(senderOrApp: String, replyText: String): String {
        val needle = senderOrApp.trim().lowercase()
        val target = recent.firstOrNull {
            it.replyAction != null && (
                it.sender.lowercase().contains(needle) ||
                it.appLabel.lowercase().contains(needle)
            )
        } ?: return "Bhai '$senderOrApp' ka koi reply-able notification nahi mila."

        val action = target.replyAction ?: return "Is notification pe direct reply supported nahi hai."
        val remoteInputs = action.remoteInputs ?: return "RemoteInput missing."

        return try {
            val fillIntent = Intent()
            val bundle = Bundle()
            for (input in remoteInputs) {
                bundle.putCharSequence(input.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(remoteInputs, fillIntent, bundle)
            action.actionIntent.send(this, 0, fillIntent)
            "Reply bhej diya ${target.sender} (${target.appLabel}) ko: '$replyText'"
        } catch (e: Exception) {
            "Reply bhejne mein error aaya: ${e.localizedMessage}"
        }
    }

    companion object {
        @Volatile
        var instance: AzaiNotificationService? = null
            private set

        val recent = CopyOnWriteArrayList<CapturedNotification>()
    }
}
