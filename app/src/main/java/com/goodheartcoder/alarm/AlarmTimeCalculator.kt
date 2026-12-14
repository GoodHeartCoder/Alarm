package com.goodheartcoder.alarm

import java.util.Calendar

object AlarmTimeCalculator {
    fun nextTriggerMillis(alarm: Alarm, nowMillis: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
        }

        if (alarm.daysMask == 0) {
            if (!candidate.after(now)) candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }

        for (dayOffset in 0..7) {
            candidate.timeInMillis = nowMillis
            candidate.add(Calendar.DAY_OF_YEAR, dayOffset)
            candidate.set(Calendar.SECOND, 0)
            candidate.set(Calendar.MILLISECOND, 0)
            candidate.set(Calendar.HOUR_OF_DAY, alarm.hour)
            candidate.set(Calendar.MINUTE, alarm.minute)
            val bit = 1 shl mondayBasedDay(candidate)
            if ((alarm.daysMask and bit) != 0 && candidate.after(now)) {
                return candidate.timeInMillis
            }
        }

        error("Unable to find next alarm occurrence")
    }

    fun mondayBasedDay(calendar: Calendar): Int {
        return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }
}
