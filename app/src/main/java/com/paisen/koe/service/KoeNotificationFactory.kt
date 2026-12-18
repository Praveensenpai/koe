package com.paisen.koe.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.paisen.koe.MainActivity
import com.paisen.koe.R

/** Creates and updates Koe's persistent low-priority foreground notification. */
internal object KoeNotificationFactory {
    const val CHANNEL_ID = "koe_bubble_channel"
    const val NOTIFICATION_ID = 4101
    const val ACTION_PAUSE_TOGGLE = "com.paisen.koe.ACTION_PAUSE_TOGGLE"
    const val ACTION_STOP = "com.paisen.koe.ACTION_STOP"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun update(context: Context, paused: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, build(context, paused))
    }

    fun build(context: Context, paused: Boolean): Notification {
        val openPending = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pausePending = PendingIntent.getService(
            context,
            11,
            Intent(context, KoeForegroundService::class.java).setAction(ACTION_PAUSE_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseLabel = if (paused) "Resume Bubble" else "Pause Bubble"
        val contentText = if (paused) "Floating bubble paused" else "Floating bubble ready"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_koe_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, pauseLabel, pausePending)
            .addAction(0, "Open Koe", openPending)
            .build()
    }
}
