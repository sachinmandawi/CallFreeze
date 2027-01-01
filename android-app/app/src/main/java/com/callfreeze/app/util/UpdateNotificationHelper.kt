package com.callfreeze.app.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.callfreeze.app.MainActivity
import com.callfreeze.app.R
import com.callfreeze.app.receiver.UpdateNotificationReceiver

object UpdateNotificationHelper {
    const val CHANNEL_ID = "callfreeze_updates"
    const val NOTIF_ID = 4001
    const val ACTION_CHECK_UPDATE = "com.callfreeze.app.action.CHECK_UPDATE"
    const val EXTRA_OPEN_UPDATE_CHECK = "com.callfreeze.app.extra.OPEN_UPDATE_CHECK"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "App Updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Notifies when a new CallFreeze release is available on GitHub"
                }
            )
        }
    }

    fun schedulePeriodicCheck(context: Context) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            appCtx,
            401,
            Intent(appCtx, UpdateNotificationReceiver::class.java).apply { action = ACTION_CHECK_UPDATE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(
            AlarmManager.RTC,
            System.currentTimeMillis() + CHECK_INTERVAL_MS,
            CHECK_INTERVAL_MS,
            pi
        )
    }

    fun showUpdateAvailable(context: Context, version: String) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val pi = PendingIntent.getActivity(
            context,
            402,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UPDATE_CHECK, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_callfreeze_logo_mono)
            .setColor(0xFF0EA5E9.toInt())
            .setContentTitle("CallFreeze $version")
            .setContentText("Tap to update")
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
        try {
            nm.notify(NOTIF_ID, notif)
        } catch (_: SecurityException) {}
    }
}
