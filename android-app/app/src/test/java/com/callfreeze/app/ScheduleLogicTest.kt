package com.callfreeze.app

import com.callfreeze.app.util.ScheduleLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ScheduleLogicTest {

    @Test
    fun overnightWindowChecksPreviousDay() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 5, 2, 0, 0) // Monday 02:00 UTC -> Sunday night window
        }
        assertTrue(ScheduleLogic.isWithinFreezeWindow(23, 0, 7, 0, setOf(Calendar.SUNDAY), cal.timeInMillis, tz))
        assertFalse(ScheduleLogic.isWithinFreezeWindow(23, 0, 7, 0, setOf(Calendar.MONDAY), cal.timeInMillis, tz))
    }

    @Test
    fun formats12HourAndRemainingDuration() {
        assertEquals("11:05 PM", ScheduleLogic.formatTime12Hour(23, 5))
        assertEquals("12:00 AM", ScheduleLogic.formatTime12Hour(0, 0))
        assertEquals("1h 30m", ScheduleLogic.formatRemainingDuration(90L * 60_000L))
    }

    @Test
    fun earlyAlarmOffsetAdvancesToNextDayAndHandlesSameDayBoundaries() {
        val tz = TimeZone.getTimeZone("UTC")
        val earlyStart = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 5, 22, 59, 55)
            set(Calendar.MILLISECOND, 0)
        }
        val next = ScheduleLogic.computeNextTriggerTime(
            23, 0, (1..7).toSet(), earlyStart.timeInMillis + 60_000L, tz
        )
        val nextCal = Calendar.getInstance(tz).apply { timeInMillis = next }
        assertEquals(6, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(23, nextCal.get(Calendar.HOUR_OF_DAY))

        // Same-day window [09:00, 17:00)
        val atStart = Calendar.getInstance(tz).apply { set(2026, Calendar.JANUARY, 5, 9, 0, 0) }
        val atEnd = Calendar.getInstance(tz).apply { set(2026, Calendar.JANUARY, 5, 17, 0, 0) }
        assertTrue(ScheduleLogic.isWithinFreezeWindow(9, 0, 17, 0, (1..7).toSet(), atStart.timeInMillis, tz))
        assertFalse(ScheduleLogic.isWithinFreezeWindow(9, 0, 17, 0, (1..7).toSet(), atEnd.timeInMillis, tz))
        assertFalse(ScheduleLogic.isWithinFreezeWindow(11, 0, 11, 0, (1..7).toSet(), atStart.timeInMillis, tz))
    }
}
