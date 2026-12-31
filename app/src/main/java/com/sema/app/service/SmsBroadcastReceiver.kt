package com.sema.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat

class SmsBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Reassemble multi-part SMS grouped by originating sender address
        val grouped = linkedMapOf<String, StringBuilder>()
        var latestTimestamp = System.currentTimeMillis()
        for (part in messages) {
            val sender = part.displayOriginatingAddress ?: part.originatingAddress ?: continue
            val body = part.displayMessageBody ?: part.messageBody ?: ""
            latestTimestamp = part.timestampMillis.takeIf { it > 0L } ?: latestTimestamp
            grouped.getOrPut(sender) { StringBuilder() }.append(body)
        }

        for ((sender, bodyBuilder) in grouped) {
            val fullBody = bodyBuilder.toString().trim()
            if (fullBody.isEmpty()) continue
            Log.d(TAG, "Received SMS from=$sender len=${fullBody.length}")
            val serviceIntent = Intent(context, AnnouncementForegroundService::class.java).apply {
                action = AnnouncementForegroundService.ACTION_PROCESS_SMS
                putExtra(AnnouncementForegroundService.EXTRA_SENDER, sender)
                putExtra(AnnouncementForegroundService.EXTRA_BODY, fullBody)
                putExtra(AnnouncementForegroundService.EXTRA_TIMESTAMP, latestTimestamp)
            }
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to start AnnouncementForegroundService", e)
            }
        }
    }

    companion object {
        private const val TAG = "SemaSmsReceiver"
    }
}
