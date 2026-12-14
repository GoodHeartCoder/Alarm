package com.goodheartcoder.alarm

import org.json.JSONObject

data class Alarm(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val enabled: Boolean,
    val soundUri: String?,
    val gentleWake: Boolean,
    val startVolumePercent: Int = 100,
    val loudDurationSeconds: Long = 15L,
    val quietVolumePercent: Int = 35,
    val quietDurationSeconds: Long = 7L * 60L,
    val finalVolumePercent: Int = 100
)

object AlarmJson {
    fun encode(alarms: List<Alarm>): String = alarms.joinToString(prefix = "[", postfix = "]") { alarm ->
        JSONObject().apply {
            put("id", alarm.id)
            put("hour", alarm.hour)
            put("minute", alarm.minute)
            put("daysMask", alarm.daysMask)
            put("enabled", alarm.enabled)
            put("soundUri", alarm.soundUri)
            put("gentleWake", alarm.gentleWake)
            put("startVolumePercent", alarm.startVolumePercent)
            put("loudDurationSeconds", alarm.loudDurationSeconds)
            put("quietVolumePercent", alarm.quietVolumePercent)
            put("quietDurationSeconds", alarm.quietDurationSeconds)
            put("finalVolumePercent", alarm.finalVolumePercent)
        }.toString()
    }

    fun decode(value: String): List<Alarm> {
        return try {
            val array = org.json.JSONArray(value)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        Alarm(
                            id = item.getLong("id"),
                            hour = item.getInt("hour"),
                            minute = item.getInt("minute"),
                            daysMask = item.optInt("daysMask", 0),
                            enabled = item.optBoolean("enabled", false),
                            soundUri = item.optString("soundUri").takeUnless { it.isBlank() || it == "null" },
                            gentleWake = item.optBoolean("gentleWake", true),
                            startVolumePercent = item.optInt("startVolumePercent", 100).coerceIn(0, 100),
                            loudDurationSeconds = item.optLong("loudDurationSeconds", 15L).coerceAtLeast(1L),
                            quietVolumePercent = item.optInt("quietVolumePercent", 35).coerceIn(0, 100),
                            quietDurationSeconds = item.optLong("quietDurationSeconds", 7L * 60L).coerceAtLeast(1L),
                            finalVolumePercent = item.optInt("finalVolumePercent", 100).coerceIn(0, 100)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
