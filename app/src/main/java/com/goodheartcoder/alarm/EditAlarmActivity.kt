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
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.Calendar

class EditAlarmActivity : AppCompatActivity() {
    private val store by lazy { AlarmStore(this) }
    private var alarmId: Long = 0L
    private var hour = 7
    private var minute = 0
    private var soundUri: Uri? = null

    private lateinit var timeButton: MaterialButton
    private lateinit var soundName: TextView
    private lateinit var dayGroup: MaterialButtonToggleGroup
    private lateinit var gentleWake: SwitchMaterial
    private lateinit var dayButtons: List<MaterialButton>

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
        dayGroup = findViewById(R.id.dayToggleGroup)
        gentleWake = findViewById(R.id.gentleWakeSwitch)
        dayButtons = listOf(
            findViewById(R.id.dayMon), findViewById(R.id.dayTue), findViewById(R.id.dayWed),
            findViewById(R.id.dayThu), findViewById(R.id.dayFri), findViewById(R.id.daySat),
            findViewById(R.id.daySun)
        )
        existing?.let {
            dayButtons.forEachIndexed { index, button -> button.isChecked = it.daysMask and (1 shl index) != 0 }
            gentleWake.isChecked = it.gentleWake
        }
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
        store.save(
            Alarm(
                id = alarmId,
                hour = hour,
                minute = minute,
                daysMask = daysMask,
                enabled = if (existing) store.get(alarmId)?.enabled ?: true else true,
                soundUri = soundUri?.toString(),
                gentleWake = gentleWake.isChecked
            )
        )
        AlarmScheduler.rescheduleAll(this)
        finish()
    }

    companion object {
        const val EXTRA_ALARM_ID = "edit_alarm_id"
    }
}
