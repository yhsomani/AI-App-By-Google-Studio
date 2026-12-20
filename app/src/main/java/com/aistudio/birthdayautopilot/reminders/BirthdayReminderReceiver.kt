package com.aistudio.birthdayautopilot.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BirthdayReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_TITLE) ?: "Birthday reminder"
        val body = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_BODY)
            ?: "You have an upcoming birthday in Birthday Autopilot."
        val id = intent.getIntExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, 1001)
        ReminderAlarmScheduler.postNotification(context, id, title, body)
    }
}
