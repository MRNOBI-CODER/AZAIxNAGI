package com.azai.commander.services

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.azai.commander.AzaiApp
import com.azai.commander.data.ActionLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AzaiCallScreeningService : CallScreeningService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: "Unknown"
        scope.launch {
            val cfg = AzaiApp.instance.preferences.getConfig()
            val responseBuilder = CallResponse.Builder()

            when (cfg.callMode) {
                "BUSY_SMS" -> {
                    responseBuilder
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipCallLog(false)
                        .setSkipNotification(false)
                    sendBusySmsIfPermitted(phoneNumber, cfg.busyReplySms)
                    AzaiApp.instance.database.dao().insertActionLog(
                        ActionLogEntity(
                            toolName = "call_manager",
                            detail = "Auto-rejected $phoneNumber & sent busy SMS",
                            status = "OK"
                        )
                    )
                    AzaiCoreService.instance?.injectPromptFromSystem(
                        "Incoming call from $phoneNumber was auto-rejected because BUSY_SMS mode is ON, and busy SMS was sent. Briefly inform user."
                    )
                }
                "SPAM_ONLY" -> {
                    val isLikelySpam = phoneNumber.length < 7 || phoneNumber.startsWith("140")
                    if (isLikelySpam) {
                        responseBuilder.setDisallowCall(true).setRejectCall(true)
                        AzaiApp.instance.database.dao().insertActionLog(
                            ActionLogEntity(toolName = "call_manager", detail = "Blocked spam call $phoneNumber", status = "OK")
                        )
                    }
                }
                else -> {
                    if (cfg.callAnnounceEnabled) {
                        val callerName = resolveContactName(phoneNumber)
                        val display = if (callerName != null) "$callerName ($phoneNumber)" else phoneNumber
                        AzaiCoreService.instance?.injectPromptFromSystem(
                            "Incoming call aa raha hai $display se. User ko short aur premium tone mein announce kar ke pooch: 'Should I answer or decline, ${cfg.userName}?'. Agar user haan/uthao bole toh answer_call call kar; cut/reject bole toh end_call call kar."
                        )
                    }
                }
            }
            respondToCall(callDetails, responseBuilder.build())
        }
    }

    private fun sendBusySmsIfPermitted(number: String, text: String) {
        if (number == "Unknown") return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager?.sendTextMessage(number, null, text, null, null)
        } catch (_: Exception) {}
    }

    private fun resolveContactName(phoneNumber: String): String? {
        if (phoneNumber.isBlank() || phoneNumber == "Unknown") return null
        val hasPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phoneNumber))
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
