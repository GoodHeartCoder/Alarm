package com.goodheartcoder.alarm

import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import java.util.Calendar

class EditAlarmActivity : AppCompatActivity() {
    private val store by lazy { AlarmStore(this) }
    private var alarmId: Long = 0L
    private var hour = 7
    private var minute = 0
    private var soundUri: Uri? = null

    private lateinit var timeButton: MaterialButton
    private lateinit var soundName: TextView
    private lateinit var gentleWake: SwitchMaterial
    private lateinit var dayButtons: List<MaterialButton>
    private lateinit var startVolumeInput: TextInputEditText
    private lateinit var loudDurationInput: TextInputEditText
    private lateinit var quietVolumeInput: TextInputEditText
    private lateinit var quietDurationInput: TextInputEditText
    private lateinit var finalVolumeInput: TextInputEditText

    private val systemSoundPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            soundUri = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            updateSoundName()
        }
    }

    private val fileSoundPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Providers that do not offer persistable permissions are still usable for this session.
            }
            soundUri = uri
            updateSoundName()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_alarm)
        alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val existing = if (alarmId != 0L) store.get(alarmId) else null
        if (existing != null) {
            hour = existing.hour
            minute = existing.minute
            soundUri = existing.soundUri?.let(Uri::parse)
        } else {
            alarmId = System.currentTimeMillis()
            val now = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
            hour = now.get(Calendar.HOUR_OF_DAY)
            minute = now.get(Calendar.MINUTE)
        }

        findViewById<TextView>(R.id.editTitle).setText(if (existing == null) R.string.new_alarm else R.string.edit_alarm)
        timeButton = findViewById(R.id.timeButton)
        soundName = findViewById(R.id.soundName)
        gentleWake = findViewById(R.id.gentleWakeSwitch)
        startVolumeInput = findViewById(R.id.startVolumeInput)
        loudDurationInput = findViewById(R.id.loudDurationInput)
        quietVolumeInput = findViewById(R.id.quietVolumeInput)
        quietDurationInput = findViewById(R.id.quietDurationInput)
        finalVolumeInput = findViewById(R.id.finalVolumeInput)
        dayButtons = listOf(
            findViewById(R.id.dayMon), findViewById(R.id.dayTue), findViewById(R.id.dayWed),
            findViewById(R.id.dayThu), findViewById(R.id.dayFri), findViewById(R.id.daySat),
            findViewById(R.id.daySun)
        )
        existing?.let {
            dayButtons.forEachIndexed { index, button -> button.isChecked = it.daysMask and (1 shl index) != 0 }
            gentleWake.isChecked = it.gentleWake
        }
        startVolumeInput.setText((existing?.startVolumePercent ?: DEFAULT_START_VOLUME_PERCENT).toString())
        loudDurationInput.setText((existing?.loudDurationSeconds ?: DEFAULT_LOUD_DURATION_SECONDS).toString())
        quietVolumeInput.setText((existing?.quietVolumePercent ?: DEFAULT_QUIET_VOLUME_PERCENT).toString())
        quietDurationInput.setText((existing?.quietDurationSeconds ?: DEFAULT_QUIET_DURATION_SECONDS).toString())
        finalVolumeInput.setText((existing?.finalVolumePercent ?: DEFAULT_FINAL_VOLUME_PERCENT).toString())
        gentleWake.setOnCheckedChangeListener { _, checked -> setPatternInputsEnabled(checked) }
        setPatternInputsEnabled(gentleWake.isChecked)
        updateTimeLabel()
        updateSoundName()

        timeButton.setOnClickListener { showTimePicker() }
        findViewById<MaterialButton>(R.id.systemSoundButton).setOnClickListener { pickSystemSound() }
        findViewById<MaterialButton>(R.id.fileSoundButton).setOnClickListener { fileSoundPicker.launch(arrayOf("audio/*")) }
        findViewById<MaterialButton>(R.id.cancelButton).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.saveButton).setOnClickListener { saveAlarm(existing != null) }
    }

    private fun showTimePicker() {
        TimePickerDialog(this, { _, selectedHour, selectedMinute ->
            hour = selectedHour
            minute = selectedMinute
            updateTimeLabel()
        }, hour, minute, DateFormat.is24HourFormat(this)).show()
    }

    private fun updateTimeLabel() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        timeButton.text = DateFormat.getTimeFormat(this).format(calendar.time)
    }

    private fun pickSystemSound() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, soundUri)
        }
        systemSoundPicker.launch(intent)
    }

    private fun updateSoundName() {
        val selectedUri = soundUri
        soundName.text = if (selectedUri == null) {
            getString(R.string.default_alarm_sound)
        } else {
            RingtoneManager.getRingtone(this, selectedUri)?.getTitle(this)
                ?: getString(R.string.default_alarm_sound)
        }
    }

    private fun saveAlarm(existing: Boolean) {
        var daysMask = 0
        dayButtons.forEachIndexed { index, button -> if (button.isChecked) daysMask = daysMask or (1 shl index) }
        val startVolume = readNumber(startVolumeInput, DEFAULT_START_VOLUME_PERCENT, 0, 100)
        val loudDuration = readNumber(loudDurationInput, DEFAULT_LOUD_DURATION_SECONDS, 1, MAX_PATTERN_SECONDS)
        val quietVolume = readNumber(quietVolumeInput, DEFAULT_QUIET_VOLUME_PERCENT, 0, 100)
        val quietDuration = readNumber(quietDurationInput, DEFAULT_QUIET_DURATION_SECONDS, 1, MAX_PATTERN_SECONDS)
        val finalVolume = readNumber(finalVolumeInput, DEFAULT_FINAL_VOLUME_PERCENT, 0, 100)
        store.save(
            Alarm(
                id = alarmId,
                hour = hour,
                minute = minute,
                daysMask = daysMask,
                enabled = if (existing) store.get(alarmId)?.enabled ?: true else true,
                soundUri = soundUri?.toString(),
                gentleWake = gentleWake.isChecked,
                startVolumePercent = startVolume,
                loudDurationSeconds = loudDuration,
                quietVolumePercent = quietVolume,
                quietDurationSeconds = quietDuration,
                finalVolumePercent = finalVolume
            )
        )
        AlarmScheduler.rescheduleAll(this)
        finish()
    }

    private fun readNumber(input: TextInputEditText, fallback: Long, minimum: Long, maximum: Long): Long {
        return input.text?.toString()?.trim()?.toLongOrNull()?.coerceIn(minimum, maximum) ?: fallback
    }

    private fun readNumber(input: TextInputEditText, fallback: Int, minimum: Int, maximum: Int): Int {
        return input.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(minimum, maximum) ?: fallback
    }

    private fun setPatternInputsEnabled(enabled: Boolean) {
        listOf(startVolumeInput, loudDurationInput, quietVolumeInput, quietDurationInput, finalVolumeInput)
            .forEach { it.isEnabled = enabled }
    }

    companion object {
        const val EXTRA_ALARM_ID = "edit_alarm_id"
        private const val DEFAULT_START_VOLUME_PERCENT = 100
        private const val DEFAULT_LOUD_DURATION_SECONDS = 15L
        private const val DEFAULT_QUIET_VOLUME_PERCENT = 35
        private const val DEFAULT_QUIET_DURATION_SECONDS = 7L * 60L
        private const val DEFAULT_FINAL_VOLUME_PERCENT = 100
        private const val MAX_PATTERN_SECONDS = 24L * 60L * 60L
    }
}
