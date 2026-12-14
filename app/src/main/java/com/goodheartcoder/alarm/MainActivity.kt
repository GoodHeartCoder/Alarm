package com.goodheartcoder.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {
    private lateinit var adapter: AlarmAdapter
    private lateinit var emptyMessage: TextView
    private val store by lazy { AlarmStore(this) }
    private var onboarding = false
    private var awaitingSettingsReturn = false

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { openNextPermission() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        emptyMessage = findViewById(R.id.emptyMessage)
        adapter = AlarmAdapter(
            onOpen = { alarm -> openEditor(alarm.id) },
            onToggle = { alarm, enabled ->
                store.save(alarm.copy(enabled = enabled))
                AlarmScheduler.rescheduleAll(this)
                refresh()
            },
            onDelete = { alarm -> confirmDelete(alarm) }
        )
        findViewById<RecyclerView>(R.id.alarmList).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
        findViewById<MaterialButton>(R.id.addAlarmButton).setOnClickListener { openEditor(null) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        if (awaitingSettingsReturn) {
            awaitingSettingsReturn = false
            if (onboarding) openNextPermission()
        } else if (!getPreferences(Context.MODE_PRIVATE).getBoolean(KEY_ONBOARDING_SHOWN, false)) {
            showPermissionIntro()
        }
    }

    private fun refresh() {
        val alarms = store.getAll()
        adapter.submitList(alarms)
        emptyMessage.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE
        AlarmScheduler.rescheduleAll(this)
    }

    private fun openEditor(id: Long?) {
        startActivity(Intent(this, EditAlarmActivity::class.java).apply {
            if (id != null) putExtra(EditAlarmActivity.EXTRA_ALARM_ID, id)
        })
    }

    private fun confirmDelete(alarm: Alarm) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.delete_alarm))
            .setMessage(getString(R.string.delete_alarm_message))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                AlarmScheduler.cancel(this, alarm.id)
                store.delete(alarm.id)
                refresh()
            }
            .show()
    }

    private fun showPermissionIntro() {
        getPreferences(Context.MODE_PRIVATE).edit().putBoolean(KEY_ONBOARDING_SHOWN, true).apply()
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_title)
            .setMessage(R.string.permission_message)
            .setNegativeButton(R.string.later, null)
            .setPositiveButton(R.string.continue_text) { _, _ ->
                onboarding = true
                openNextPermission()
            }
            .show()
    }

    private fun openNextPermission() {
        if (!onboarding) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        val alarmManager = getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            awaitingSettingsReturn = true
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            })
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val notifications = getSystemService(NotificationManager::class.java)
            if (!notifications.canUseFullScreenIntent()) {
                awaitingSettingsReturn = true
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:$packageName")
                })
                return
            }
        }

        val powerManager = getSystemService(PowerManager::class.java)
        if (!powerManager.isIgnoringBatteryOptimizations(packageName)) {
            try {
                awaitingSettingsReturn = true
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                })
                return
            } catch (_: Exception) {
                // Some Go builds do not expose this settings page.
            }
        }
        onboarding = false
        AlarmScheduler.rescheduleAll(this)
    }

    companion object {
        private const val KEY_ONBOARDING_SHOWN = "permission_intro_shown"
    }
}
