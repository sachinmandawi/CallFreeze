package com.callfreeze.app.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.callfreeze.app.MainActivity
import com.callfreeze.app.R
import com.callfreeze.app.core.BackendKind
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.FreezeReason
import com.callfreeze.app.core.ShellBackend
import com.callfreeze.app.service.FreezeMonitorService
import com.callfreeze.app.util.AppLogger
import com.callfreeze.app.util.ScheduleHelper
import com.callfreeze.app.util.ScheduleLogic
import com.callfreeze.app.util.UpdateNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return
        val appCtx = context.applicationContext
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        fun finishOnce() {
            if (finished.compareAndSet(false, true)) {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }

        val isReboot = action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON"

        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8500L) {
                    ScheduleHelper.scheduleDailyWindow(appCtx)
                    UpdateNotificationHelper.schedulePeriodicCheck(appCtx)

                    val snap = FreezePrefs.getSnapshot(appCtx)
                    if (snap != null && isReboot) {
                        val backend = ShellBackend.resolveBackend(appCtx)
                        if (backend == BackendKind.ROOT && FreezePrefs.isRebootReapplyEnabled(appCtx)) {
                            AppLogger.i("BootReceiver", "Root available after $action -> keeping CallFreeze active")
                            val reapplyRes = CallFreezeController.freeze(
                                appCtx,
                                slots = snap.activeSlots,
                                reason = runCatching { FreezeReason.valueOf(snap.reason) }.getOrDefault(FreezeReason.MANUAL),
                                keep5gNr = snap.keep5gNr
                            )
                            if (reapplyRes.isFailure) {
                                AppLogger.w("BootReceiver", "Root reboot re-apply failed: ${reapplyRes.exceptionOrNull()?.message}")
                                showRebootRestoreReminder(appCtx)
                            }
                            FreezeMonitorService.start(appCtx)
                        } else {
                            showRebootRestoreReminder(appCtx)
                        }
                    } else if (snap == null && FreezePrefs.isScheduleEnabled(appCtx)) {
                        val inWindow = ScheduleLogic.isWithinFreezeWindow(
                            FreezePrefs.getStartHour(appCtx),
                            FreezePrefs.getStartMinute(appCtx),
                            FreezePrefs.getEndHour(appCtx),
                            FreezePrefs.getEndMinute(appCtx),
                            FreezePrefs.getScheduleDays(appCtx),
                            System.currentTimeMillis()
                        )
                        if (inWindow && ShellBackend.resolveBackend(appCtx) != BackendKind.NONE) {
                            CallFreezeController.freeze(appCtx, reason = FreezeReason.SCHEDULE)
                        }
                    }
                    if (FreezeMonitorService.shouldStayAlive(appCtx)) {
                        FreezeMonitorService.start(appCtx)
                    }
                }
            } catch (t: Throwable) {
                AppLogger.w("BootReceiver", "Boot handling failed", t)
            } finally {
                finishOnce()
            }
        }
    }

    private fun showRebootRestoreReminder(context: Context) {
        FreezeMonitorService.ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val pi = PendingIntent.getActivity(
            context,
            309,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, FreezeMonitorService.ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_callfreeze_logo_mono)
            .setColor(0xFF0EA5E9.toInt())
            .setContentTitle("CallFreeze was ON")
            .setContentText("Tap to restore network safely")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
        try { nm.notify(3009, notif) } catch (_: SecurityException) {}
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
