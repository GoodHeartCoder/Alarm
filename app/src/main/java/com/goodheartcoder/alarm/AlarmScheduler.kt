package com.goodheartcoder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

object AlarmScheduler {
    const val EXTRA_ALARM_ID = "alarm_id"

    fun rescheduleAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
        AlarmStore(appContext).getAll().forEach { alarm ->
            cancel(appContext, alarm.id)
            if (alarm.enabled && canScheduleExact(alarmManager)) schedule(appContext, alarm)
        }
    }

    fun schedule(context: Context, alarm: Alarm) {
        if (!alarm.enabled) return
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
        if (!canScheduleExact(alarmManager)) return

        val operation = alarmPendingIntent(appContext, alarm.id)
        val showIntent = PendingIntent.getActivity(
            appContext,
            SHOW_INTENT_REQUEST_CODE,
            Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val trigger = AlarmTimeCalculator.nextTriggerMillis(alarm)
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, showIntent), operation)
    }

    fun cancel(context: Context, alarmId: Long) {
        val appContext = context.applicationContext
        appContext.getSystemService(AlarmManager::class.java)
            .cancel(alarmPendingIntent(appContext, alarmId))
    }

    fun alarmPendingIntent(context: Context, alarmId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setData(Uri.parse("alarm:$alarmId"))
            .putExtra(EXTRA_ALARM_ID, alarmId)
        return PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canScheduleExact(alarmManager: AlarmManager): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    private const val SHOW_INTENT_REQUEST_CODE = 7001
}
