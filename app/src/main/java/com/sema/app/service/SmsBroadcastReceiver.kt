package com.sema.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.sema.app.SemaApplication
import com.sema.app.data.local.TransactionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
        if (grouped.isEmpty()) return

        val pendingResult = goAsync()
        val app = context.applicationContext as SemaApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.preferencesRepository.snapshot()
                if (!settings.monitoringEnabled) {
                    Log.d(TAG, "Monitoring paused; skipping incoming SMS")
                    return@launch
                }

                for ((sender, bodyBuilder) in grouped) {
                    val fullBody = bodyBuilder.toString().trim()
                    if (fullBody.isEmpty()) continue

                    // Pre-filter and parse before starting a ForegroundService so personal SMS
                    // and telecom promos never waste FGS quota or trigger OEM background throttling.
                    val parsed = app.parserRegistry.parse(
                        senderAddress = sender,
                        rawBody = fullBody,
                        timestampMillis = latestTimestamp,
                        enabledBankIds = settings.enabledBankIds,
                        customSendersByBank = settings.customSendersByBank,
                        globalCustomSenders = settings.globalCustomSenders
                    ) ?: continue

                    if (!parsed.transactionType.announceableByUser) {
                        Log.d(TAG, "Ignored non-announceable type ${parsed.transactionType} from $sender")
                        continue
                    }

                    val insertedId = app.database.transactionDao()
                        .insertIgnore(TransactionEntity.fromDomain(parsed))
                    if (insertedId == -1L) {
                        Log.d(TAG, "Duplicate transaction suppressed: ${parsed.dedupKey}")
                        continue
                    }

                    if (parsed.transactionType !in settings.enabledTransactionTypes) {
                        Log.d(TAG, "Type ${parsed.transactionType} saved to history but announcement disabled")
                        continue
                    }

                    Log.i(TAG, "Matched ${parsed.bankId} ${parsed.transactionType} ${parsed.formattedAmount()} from=$sender")
                    val serviceIntent = Intent(context, AnnouncementForegroundService::class.java).apply {
                        action = AnnouncementForegroundService.ACTION_ANNOUNCE_SAVED
                        putExtra(AnnouncementForegroundService.EXTRA_DEDUP_KEY, parsed.dedupKey)
                    }
                    try {
                        ContextCompat.startForegroundService(context, serviceIntent)
                    } catch (e: Throwable) {
                        Log.e(TAG, "Failed to start AnnouncementForegroundService (tx already saved)", e)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error processing incoming SMS in receiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SemaSmsReceiver"
    }
}
