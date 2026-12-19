package com.airmic.app.service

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
import androidx.core.app.ServiceCompat
import com.airmic.app.AirMicApplication
import com.airmic.app.MainActivity
import com.airmic.app.R
import com.airmic.app.util.PermissionHelper

/**
 * Keeps microphone capture and A2DP output routing alive safely while the user hosts,
 * even if the screen dims or the user briefly switches apps.
 */
class LiveMicService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val app = application as AirMicApplication
                app.audioEngine.setLive(false)
                app.audioEngine.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_STATE -> {
                val isLive = intent.getBooleanExtra(EXTRA_IS_LIVE, false)
                val notificationManager = getSystemService(NotificationManager::class.java)
                notificationManager.notify(NOTIFICATION_ID, buildNotification(isLive))
                return START_STICKY
            }
            else -> {
                if (!PermissionHelper.hasRecordAudio(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val isLive = intent?.getBooleanExtra(EXTRA_IS_LIVE, false) ?: false
                val notification = buildNotification(isLive)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(isLive: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LiveMicService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = getString(
            if (isLive) R.string.notification_title_live else R.string.notification_title_muted
        )
        val text = getString(
            if (isLive) R.string.notification_text_live else R.string.notification_text_muted
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "airmic_live_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.airmic.app.action.START"
        const val ACTION_STOP = "com.airmic.app.action.STOP"
        const val ACTION_UPDATE_STATE = "com.airmic.app.action.UPDATE_STATE"
        const val EXTRA_IS_LIVE = "extra_is_live"

        fun start(context: Context, isLive: Boolean) {
            val intent = Intent(context, LiveMicService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IS_LIVE, isLive)
            }
            context.startForegroundService(intent)
        }

        fun updateLiveState(context: Context, isLive: Boolean) {
            val intent = Intent(context, LiveMicService::class.java).apply {
                action = ACTION_UPDATE_STATE
                putExtra(EXTRA_IS_LIVE, isLive)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LiveMicService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
