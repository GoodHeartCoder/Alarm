package com.goodheartcoder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId < 0) return

        val store = AlarmStore(context)
        val alarm = store.get(alarmId) ?: return
        if (!alarm.enabled) return

        if (alarm.daysMask == 0) {
            store.save(alarm.copy(enabled = false))
        }
        AlarmScheduler.rescheduleAll(context)

        val serviceIntent = Intent(context, RingingService::class.java)
            .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id)
            .putExtra(RingingService.EXTRA_DISPLAY_TIME, formatTime(context, alarm.hour, alarm.minute))
            .putExtra(RingingService.EXTRA_SOUND_URI, alarm.soundUri)
            .putExtra(RingingService.EXTRA_GENTLE_WAKE, alarm.gentleWake)
            .putExtra(RingingService.EXTRA_START_VOLUME, alarm.startVolumePercent)
            .putExtra(RingingService.EXTRA_LOUD_DURATION, alarm.loudDurationSeconds)
            .putExtra(RingingService.EXTRA_QUIET_VOLUME, alarm.quietVolumePercent)
            .putExtra(RingingService.EXTRA_QUIET_DURATION, alarm.quietDurationSeconds)
            .putExtra(RingingService.EXTRA_FINAL_VOLUME, alarm.finalVolumePercent)
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    private fun formatTime(context: Context, hour: Int, minute: Int): String {
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
        }
        return android.text.format.DateFormat.getTimeFormat(context).format(calendar.time)
    }
}
