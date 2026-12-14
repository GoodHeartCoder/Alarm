package com.goodheartcoder.alarm

import android.os.Bundle
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class RingingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContentView(R.layout.activity_ringing)
        updateTime(intent)
        findViewById<MaterialButton>(R.id.stopButton).setOnClickListener { stopAlarm() }
    }

    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateTime(intent)
    }

    private fun updateTime(intent: android.content.Intent?) {
        findViewById<TextView>(R.id.ringingTime).text =
            intent?.getStringExtra(RingingService.EXTRA_DISPLAY_TIME).orEmpty()
    }

    private fun stopAlarm() {
        startService(android.content.Intent(this, RingingService::class.java).setAction(RingingService.ACTION_STOP))
        finishAndRemoveTask()
    }

    private fun showOverLockScreen() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
