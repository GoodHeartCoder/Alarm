package com.goodheartcoder.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AlarmTimeCalculatorTest {
    @Test
    fun oneTimeAlarmMovesToTomorrowWhenTimePassed() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 10, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = Alarm(1, 9, 15, 0, true, null, true)
        val result = Calendar.getInstance().apply { timeInMillis = AlarmTimeCalculator.nextTriggerMillis(alarm, now.timeInMillis) }
        assertEquals(11, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, result.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, result.get(Calendar.MINUTE))
    }

    @Test
    fun repeatingAlarmChoosesNextSelectedDay() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 10, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Friday only; June 10, 2026 is Wednesday.
        val alarm = Alarm(1, 7, 0, 1 shl 4, true, null, true)
        val result = Calendar.getInstance().apply { timeInMillis = AlarmTimeCalculator.nextTriggerMillis(alarm, now.timeInMillis) }
        assertEquals(Calendar.FRIDAY, result.get(Calendar.DAY_OF_WEEK))
        assertTrue(result.timeInMillis > now.timeInMillis)
    }
}
