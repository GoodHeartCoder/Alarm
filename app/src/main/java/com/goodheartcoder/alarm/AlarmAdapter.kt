package com.goodheartcoder.alarm

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.Calendar

class AlarmAdapter(
    private val onOpen: (Alarm) -> Unit,
    private val onToggle: (Alarm, Boolean) -> Unit,
    private val onDelete: (Alarm) -> Unit
) : RecyclerView.Adapter<AlarmAdapter.AlarmViewHolder>() {
    private var alarms: List<Alarm> = emptyList()

    fun submitList(newAlarms: List<Alarm>) {
        alarms = newAlarms.sortedBy { it.id }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlarmViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_alarm, parent, false)
        return AlarmViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlarmViewHolder, position: Int) {
        holder.bind(alarms[position])
    }

    override fun getItemCount(): Int = alarms.size

    inner class AlarmViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val time: TextView = view.findViewById(R.id.alarmTime)
        private val days: TextView = view.findViewById(R.id.alarmDays)
        private val enabled: SwitchMaterial = view.findViewById(R.id.alarmEnabled)
        private val delete: ImageButton = view.findViewById(R.id.deleteAlarm)
        private val touchArea: View = view.findViewById(R.id.alarmTouchArea)

        fun bind(alarm: Alarm) {
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
            }
            time.text = DateFormat.getTimeFormat(itemView.context).format(calendar.time)
            days.text = daysSummary(itemView.context, alarm.daysMask)
            enabled.setOnCheckedChangeListener(null)
            enabled.isChecked = alarm.enabled
            enabled.setOnCheckedChangeListener { _, checked -> onToggle(alarm, checked) }
            touchArea.setOnClickListener { onOpen(alarm) }
            delete.setOnClickListener { onDelete(alarm) }
        }
    }

    companion object {
        fun daysSummary(context: android.content.Context, mask: Int): String {
            if (mask == 0) return context.getString(R.string.once)
            val labels = intArrayOf(
                R.string.day_mon, R.string.day_tue, R.string.day_wed, R.string.day_thu,
                R.string.day_fri, R.string.day_sat, R.string.day_sun
            )
            return labels.toList().mapIndexedNotNull { index, label ->
                if ((mask and (1 shl index)) != 0) context.getString(label) else null
            }.joinToString(" ")
        }
    }
}
