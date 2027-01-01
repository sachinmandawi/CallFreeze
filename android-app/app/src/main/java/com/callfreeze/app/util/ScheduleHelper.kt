package com.callfreeze.app.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.receiver.ScheduleReceiver

object ScheduleHelper {
    const val ACTION_AUTO_OFF = "com.callfreeze.app.ACTION_AUTO_OFF"
    const val ACTION_SCHEDULE_START = "com.callfreeze.app.ACTION_SCHEDULE_START"
    const val ACTION_SCHEDULE_END = "com.callfreeze.app.ACTION_SCHEDULE_END"
    const val ACTION_SCREEN_OFF_RESTORE = "com.callfreeze.app.ACTION_SCREEN_OFF_RESTORE"

    private const val REQ_AUTO_OFF = 201
    private const val REQ_SCHED_START = 202
    private const val REQ_SCHED_END = 203
    private const val REQ_SCREEN_OFF_RESTORE = 204

    private fun pendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, ScheduleReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarmSafely(context: Context, triggerAtMs: Long, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } catch (t: Throwable) {
            AppLogger.w("ScheduleHelper", "Failed to set alarm", t)
        }
    }

    fun scheduleAutoOff(context: Context, triggerAtMs: Long) {
        val appCtx = context.applicationContext
        if (triggerAtMs <= System.currentTimeMillis()) return
        setAlarmSafely(appCtx, triggerAtMs, pendingIntent(appCtx, ACTION_AUTO_OFF, REQ_AUTO_OFF))
        AppLogger.i("ScheduleHelper", "Auto-off scheduled in ${ScheduleLogic.formatRemainingDuration(triggerAtMs - System.currentTimeMillis())}")
    }

    fun cancelAutoOff(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pendingIntent(context.applicationContext, ACTION_AUTO_OFF, REQ_AUTO_OFF))
    }

    fun scheduleScreenOffRestore(context: Context, delayMs: Long = FreezePrefs.SCREEN_OFF_RESTORE_DELAY_MS) {
        val appCtx = context.applicationContext
        val triggerAt = System.currentTimeMillis() + delayMs.coerceAtLeast(60_000L)
        setAlarmSafely(appCtx, triggerAt, pendingIntent(appCtx, ACTION_SCREEN_OFF_RESTORE, REQ_SCREEN_OFF_RESTORE))
    }

    fun cancelScreenOffRestore(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pendingIntent(context.applicationContext, ACTION_SCREEN_OFF_RESTORE, REQ_SCREEN_OFF_RESTORE))
    }

    fun scheduleDailyWindow(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val appCtx = context.applicationContext
        if (!FreezePrefs.isScheduleEnabled(appCtx)) {
            cancelDailyWindow(appCtx)
            return
        }
        val startH = FreezePrefs.getStartHour(appCtx)
        val startM = FreezePrefs.getStartMinute(appCtx)
        val endH = FreezePrefs.getEndHour(appCtx)
        val endM = FreezePrefs.getEndMinute(appCtx)
        if (startH == endH && startM == endM) {
            cancelDailyWindow(appCtx)
            return
        }
        val days = FreezePrefs.getScheduleDays(appCtx)

        val nextStart = ScheduleLogic.computeNextTriggerTime(startH, startM, days, nowMillis)
        val endDays = if (ScheduleLogic.isOvernightSchedule(startH, startM, endH, endM)) {
            ScheduleLogic.shiftDaysForward(days)
        } else days
        val nextEnd = ScheduleLogic.computeNextTriggerTime(endH, endM, endDays, nowMillis)

        setAlarmSafely(appCtx, nextStart, pendingIntent(appCtx, ACTION_SCHEDULE_START, REQ_SCHED_START))
        setAlarmSafely(appCtx, nextEnd, pendingIntent(appCtx, ACTION_SCHEDULE_END, REQ_SCHED_END))
        AppLogger.i(
            "ScheduleHelper",
            "Daily schedule set: ${ScheduleLogic.formatTime12Hour(startH, startM)} -> ${ScheduleLogic.formatTime12Hour(endH, endM)}"
        )
    }

    fun cancelDailyWindow(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val appCtx = context.applicationContext
        am.cancel(pendingIntent(appCtx, ACTION_SCHEDULE_START, REQ_SCHED_START))
        am.cancel(pendingIntent(appCtx, ACTION_SCHEDULE_END, REQ_SCHED_END))
    }
}
