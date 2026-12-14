package com.goodheartcoder.alarm

import android.content.Context
import android.os.Build

class AlarmStore(context: Context) {
    private val preferences = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        context.applicationContext.createDeviceProtectedStorageContext()
    } else {
        context.applicationContext
    }).getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun getAll(): List<Alarm> = AlarmJson.decode(preferences.getString(KEY_ALARMS, "[]") ?: "[]")

    fun get(id: Long): Alarm? = getAll().firstOrNull { it.id == id }

    fun save(alarm: Alarm) {
        val updated = getAll().filterNot { it.id == alarm.id } + alarm
        write(updated.sortedBy { it.id })
    }

    fun delete(id: Long) {
        write(getAll().filterNot { it.id == id })
    }

    fun replaceAll(alarms: List<Alarm>) {
        write(alarms)
    }

    private fun write(alarms: List<Alarm>) {
        preferences.edit().putString(KEY_ALARMS, AlarmJson.encode(alarms)).apply()
    }

    companion object {
        private const val PREFERENCES = "alarm_preferences"
        private const val KEY_ALARMS = "alarms"
    }
}
