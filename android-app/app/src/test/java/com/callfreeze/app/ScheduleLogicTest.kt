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
}
