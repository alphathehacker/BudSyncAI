package com.budsync.ai.service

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
import androidx.core.app.NotificationCompat
import com.budsync.ai.MainActivity
import com.budsync.ai.audio.AiAudioEngine
import com.budsync.ai.model.AudioControlMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Always-on foreground service keeping AI Noise Control or Transparency Mode
 * alive across apps and when the screen is locked, with live notification status
 * and quick Stop control.
 */
class AiNoiseService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var notifUpdateJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                AiAudioEngine.stopAll(this)
                stopSelfClean()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: AudioControlMode.AI_ANC.name
                val mode = runCatching { AudioControlMode.valueOf(modeName) }
                    .getOrDefault(AudioControlMode.AI_ANC)

                startAsForeground(mode)
                AiAudioEngine.setServiceActive(true)
                AiAudioEngine.startMode(this, mode)
                startNotificationTicker()
            }
        }
        return START_STICKY
    }

    private fun startAsForeground(mode: AudioControlMode) {
        val notification = buildNotification(mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMic = AiAudioEngine.hasMicPermission(this)
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                }
            } else if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            if (serviceType != 0) {
                startForeground(NOTIFICATION_ID, notification, serviceType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startNotificationTicker() {
        notifUpdateJob?.cancel()
        notifUpdateJob = serviceScope.launch {
            while (isActive) {
                val snap = AiAudioEngine.state.value
                if (snap.mode == AudioControlMode.OFF) {
                    stopSelfClean()
                    break
                }
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(snap.mode))
                delay(1500)
            }
        }
    }

    private fun buildNotification(mode: AudioControlMode): Notification {
        val snap = AiAudioEngine.state.value
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AiNoiseService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            snap.isPausedForCall -> "BudSync AI • Paused for call"
            mode == AudioControlMode.TRANSPARENCY -> "Transparency Mode Active"
            else -> "AI Noise Control • ${snap.ancProfile.label}"
        }

        val text = when {
            snap.isPausedForCall -> "Will resume automatically when your call ends"
            mode == AudioControlMode.TRANSPARENCY ->
                "${snap.environment.label} • ${snap.ambientDb.roundToInt()} dB • Hiss gate ${if (snap.noiseGateEnabled) "ON" else "OFF"}"
            snap.maskSoundType == com.budsync.ai.model.MaskSoundType.SILENT ->
                "${snap.environment.label} • ${snap.ambientDb.roundToInt()} dB • Silent (no air noise)"
            else ->
                "${snap.environment.label} • ${snap.ambientDb.roundToInt()} dB • ${snap.maskSoundType.label}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn Off", stopPending)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Always-On AI Noise Control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps AI Noise Control and Transparency active across apps"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopSelfClean() {
        notifUpdateJob?.cancel()
        AiAudioEngine.setServiceActive(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        notifUpdateJob?.cancel()
        serviceScope.cancel()
        AiAudioEngine.setServiceActive(false)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "budsync_ai_noise_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.budsync.ai.action.START_AI_NOISE"
        const val ACTION_STOP = "com.budsync.ai.action.STOP_AI_NOISE"
        const val EXTRA_MODE = "extra_mode"

        fun start(context: Context, mode: AudioControlMode) {
            val intent = Intent(context, AiNoiseService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AiNoiseService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {
                AiAudioEngine.stopAll()
            }
        }
    }
}
