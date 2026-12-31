package com.callfreeze.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                            CallFreezeController.restore(appCtx, reason = FreezeReason.TIMER)
                            FreezeMonitorService.stopIfNotNeeded(appCtx)
                        }
                        ScheduleHelper.ACTION_SCHEDULE_START -> {
                            if (FreezePrefs.isScheduleEnabled(appCtx)) {
                                if (FreezePrefs.getSnapshot(appCtx) == null) {
                                    val res = CallFreezeController.freeze(appCtx, reason = FreezeReason.SCHEDULE)
                                    if (res.isSuccess) FreezeMonitorService.start(appCtx)
                                }
                                ScheduleHelper.scheduleDailyWindow(appCtx)
                            }
                        }
                        ScheduleHelper.ACTION_SCHEDULE_END -> {
                            val snap = FreezePrefs.getSnapshot(appCtx)
                            if (snap?.reason == FreezeReason.SCHEDULE.name) {
                                CallFreezeController.restore(appCtx, reason = FreezeReason.SCHEDULE)
                                FreezeMonitorService.stopIfNotNeeded(appCtx)
                            }
                            if (FreezePrefs.isScheduleEnabled(appCtx)) {
                                ScheduleHelper.scheduleDailyWindow(appCtx)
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
