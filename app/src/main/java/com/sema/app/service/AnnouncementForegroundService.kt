package com.sema.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.sema.app.MainActivity
import com.sema.app.R
import com.sema.app.SemaApplication
import com.sema.app.data.local.TransactionEntity
import com.sema.app.domain.model.ParsedTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class AnnouncementForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeTasks = AtomicInteger(0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannel()
        val notification = buildNotification("Checking incoming bank notification...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val action = intent?.action
        activeTasks.incrementAndGet()
        serviceScope.launch {
            val wakeLock = acquireShortWakeLock()
            try {
                when (action) {
                    ACTION_ANNOUNCE_SAVED -> {
                        val dedupKey = intent.getStringExtra(EXTRA_DEDUP_KEY) ?: return@launch
                        handleAnnounceSaved(dedupKey)
                    }
                    ACTION_PROCESS_SMS -> {
                        val sender = intent.getStringExtra(EXTRA_SENDER) ?: return@launch
                        val body = intent.getStringExtra(EXTRA_BODY) ?: return@launch
                        val ts = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())
                        handleIncomingSms(sender, body, ts)
                    }
                    ACTION_REPLAY_LATEST -> {
                        handleReplayLatest()
                    }
                }
            } finally {
                runCatching { wakeLock?.release() }
                if (activeTasks.decrementAndGet() <= 0) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun handleAnnounceSaved(dedupKey: String) {
        val app = application as SemaApplication
        val settings = app.preferencesRepository.snapshot()
        if (!settings.monitoringEnabled) return
        val tx = app.database.transactionDao().getByDedupKey(dedupKey)?.toDomain() ?: return
        if (tx.transactionType !in settings.enabledTransactionTypes) return
        speakTransaction(app, tx, settings, repeatCount = settings.repeatCount)
    }

    private suspend fun handleIncomingSms(sender: String, body: String, timestampMillis: Long) {
        val app = application as SemaApplication
        val settings = app.preferencesRepository.snapshot()
        if (!settings.monitoringEnabled) {
            Log.d(TAG, "Monitoring paused; ignoring SMS from $sender")
            return
        }

        val parsed = app.parserRegistry.parse(
            senderAddress = sender,
            rawBody = body,
            timestampMillis = timestampMillis,
            enabledBankIds = settings.enabledBankIds,
            customSendersByBank = settings.customSendersByBank,
            globalCustomSenders = settings.globalCustomSenders
        ) ?: return

        if (!parsed.transactionType.announceableByUser) {
            Log.d(TAG, "Ignored non-announceable type ${parsed.transactionType} from $sender")
            return
        }

        val insertedId = app.database.transactionDao().insertIgnore(TransactionEntity.fromDomain(parsed))
        if (insertedId == -1L) {
            Log.d(TAG, "Duplicate transaction suppressed: ${parsed.dedupKey}")
            return
        }

        if (parsed.transactionType !in settings.enabledTransactionTypes) {
            Log.d(TAG, "Type ${parsed.transactionType} saved to history but announcement disabled by user")
            return
        }

        speakTransaction(app, parsed, settings, repeatCount = settings.repeatCount)
    }

    private suspend fun handleReplayLatest() {
        val app = application as SemaApplication
        val latest = app.database.transactionDao().getLatest()?.toDomain() ?: return
        val settings = app.preferencesRepository.snapshot()
        speakTransaction(app, latest, settings, repeatCount = 1)
    }

    private suspend fun speakTransaction(
        app: SemaApplication,
        tx: ParsedTransaction,
        settings: com.sema.app.data.preferences.UserSettings,
        repeatCount: Int = 1
    ) {
        triggerShortVibration()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification("Reading ${tx.bankName}: ${tx.formattedAmount()}"))
        app.speechCoordinator.speakTransaction(tx, settings, repeatCount = repeatCount)
    }

    private fun triggerShortVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(220L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(220L)
            }
        }
    }

    private fun acquireShortWakeLock(): PowerManager.WakeLock? {
        return runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sema:AnnouncementWakeLock").apply {
                acquire(30_000L)
            }
        }.getOrNull()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.notification_channel_desc)
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SemaAnnouncementSvc"
        private const val CHANNEL_ID = "sema_voice_announcements"
        private const val NOTIFICATION_ID = 1042

        const val ACTION_ANNOUNCE_SAVED = "com.sema.app.action.ANNOUNCE_SAVED"
        const val ACTION_PROCESS_SMS = "com.sema.app.action.PROCESS_SMS"
        const val ACTION_REPLAY_LATEST = "com.sema.app.action.REPLAY_LATEST"
        const val EXTRA_DEDUP_KEY = "extra_dedup_key"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_TIMESTAMP = "extra_timestamp"
    }
}
