package com.aistudio.birthdayautopilot.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            ReminderAlarmScheduler.rescheduleFromCache(context)
            Log.d("BootReschedule", "Rescheduled cached birthday reminders after $action.")
        } else {
            ReminderAlarmScheduler.ensureNotificationChannel(context)
        }
    }
}
