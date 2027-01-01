package com.sema.app.data.inbox

import android.content.Context
import android.provider.Telephony
import com.sema.app.data.local.TransactionDao
import com.sema.app.data.local.TransactionEntity
import com.sema.app.data.preferences.UserSettings
import com.sema.app.domain.parser.BankParserRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InboxScanResult(
    val scannedCount: Int,
    val importedCount: Int
)

class InboxScanner(
    private val context: Context,
    private val parserRegistry: BankParserRegistry,
    private val transactionDao: TransactionDao
) {
    /**
     * Scans recent SMS messages from the device inbox (without announcing historical items aloud)
     * and inserts recognized transactions for enabled banks using dedupKey conflict ignore.
     */
    suspend fun importRecentBankSms(
        settings: UserSettings,
        maxMessages: Int = 500
    ): InboxScanResult = withContext(Dispatchers.IO) {
        var scanned = 0
        var imported = 0
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val cursor = try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )
        } catch (_: SecurityException) {
            return@withContext InboxScanResult(0, 0)
        } ?: return@withContext InboxScanResult(0, 0)

        cursor.use { c ->
            val addrIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)
            while (c.moveToNext() && scanned < maxMessages) {
                scanned++
                val address = if (addrIdx >= 0) c.getString(addrIdx) ?: continue else continue
                val body = if (bodyIdx >= 0) c.getString(bodyIdx) ?: continue else continue
                val dateMs = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()

                val parsed = parserRegistry.parse(
                    senderAddress = address,
                    rawBody = body,
                    timestampMillis = dateMs,
                    enabledBankIds = settings.enabledBankIds,
                    customSendersByBank = settings.customSendersByBank,
                    globalCustomSenders = settings.globalCustomSenders
                ) ?: continue

                if (!parsed.transactionType.announceableByUser) continue

                val rowId = transactionDao.insertIgnore(TransactionEntity.fromDomain(parsed))
                if (rowId != -1L) {
                    imported++
                }
            }
        }
        InboxScanResult(scannedCount = scanned, importedCount = imported)
    }
}
