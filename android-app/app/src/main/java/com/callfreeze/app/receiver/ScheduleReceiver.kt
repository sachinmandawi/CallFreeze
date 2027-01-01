package com.callfreeze.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.FreezeReason
import com.callfreeze.app.service.FreezeMonitorService
import com.callfreeze.app.util.AppLogger
import com.callfreeze.app.util.ScheduleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appCtx = context.applicationContext
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        fun finishOnce() {
            if (finished.compareAndSet(false, true)) {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8500L) {
                    when (action) {
                        ScheduleHelper.ACTION_AUTO_OFF -> {
                            AppLogger.i("ScheduleReceiver", "Auto-off timer fired -> restoring calls")
                            val res = CallFreezeController.restore(appCtx, reason = FreezeReason.TIMER)
                            if (res.isFailure) {
                                AppLogger.w("ScheduleReceiver", "Auto-off restore failed: ${res.exceptionOrNull()?.message}")
                                FreezeMonitorService.postSafetyAlert(
                                    appCtx,
                                    "Auto-Restore Failed",
                                    "Open CallFreeze to restore calls safely"
                                )
                            }
                            FreezeMonitorService.stopIfNotNeeded(appCtx)
                        }
                        ScheduleHelper.ACTION_SCHEDULE_START -> {
                            if (FreezePrefs.isScheduleEnabled(appCtx)) {
                                if (FreezePrefs.getSnapshot(appCtx) == null) {
                                    val res = CallFreezeController.freeze(appCtx, reason = FreezeReason.SCHEDULE)
                                    if (res.isSuccess) FreezeMonitorService.start(appCtx)
                                }
                                // Offset +60s so slightly early RTC_WAKEUP alarms never double-fire immediately.
                                ScheduleHelper.scheduleDailyWindow(appCtx, System.currentTimeMillis() + 60_000L)
                            }
                        }
                        ScheduleHelper.ACTION_SCHEDULE_END -> {
                            val snap = FreezePrefs.getSnapshot(appCtx)
                            if (snap?.reason == FreezeReason.SCHEDULE.name) {
                                val res = CallFreezeController.restore(appCtx, reason = FreezeReason.SCHEDULE)
                                if (res.isFailure) {
                                    AppLogger.w("ScheduleReceiver", "Schedule restore failed: ${res.exceptionOrNull()?.message}")
                                    FreezeMonitorService.postSafetyAlert(
                                        appCtx,
                                        "Schedule Restore Failed",
                                        "Open CallFreeze to restore calls safely"
                                    )
                                }
                                FreezeMonitorService.stopIfNotNeeded(appCtx)
                            }
                            if (FreezePrefs.isScheduleEnabled(appCtx)) {
                                ScheduleHelper.scheduleDailyWindow(appCtx, System.currentTimeMillis() + 60_000L)
                            }
                        }
                        ScheduleHelper.ACTION_SCREEN_OFF_RESTORE -> {
                            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
                            val stillOff = pm?.isInteractive != true
                            if (stillOff && FreezePrefs.isScreenOffRestoreEnabled(appCtx) && FreezePrefs.getSnapshot(appCtx) != null) {
                                AppLogger.i("ScheduleReceiver", "Screen-off timeout reached -> restoring calls")
                                val res = CallFreezeController.restore(appCtx, reason = FreezeReason.SCREEN_OFF)
                                if (res.isFailure) {
                                    AppLogger.w("ScheduleReceiver", "Screen-off restore failed: ${res.exceptionOrNull()?.message}")
                                    FreezeMonitorService.postSafetyAlert(
                                        appCtx,
                                        "Screen-Off Restore Failed",
                                        "Open CallFreeze to restore calls safely"
                                    )
                                } else {
                                    FreezeMonitorService.postSafetyAlert(
                                        appCtx,
                                        "Screen-Off Restore",
                                        "Calls restored automatically"
                                    )
                                }
                                FreezeMonitorService.stopIfNotNeeded(appCtx)
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                AppLogger.w("ScheduleReceiver", "Action $action failed", t)
            } finally {
                finishOnce()
            }
        }
    }
}
