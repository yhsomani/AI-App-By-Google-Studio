package com.aistudio.birthdayautopilot.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.aistudio.birthdayautopilot.MainActivity
import com.aistudio.birthdayautopilot.R
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.ReminderKind
import com.aistudio.birthdayautopilot.domain.UserSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime

@Serializable
data class PlannedReminder(
    val requestCode: Int,
    val triggerEpochMillis: Long,
    val title: String,
    val body: String,
)

object ReminderAlarmScheduler {
    const val CHANNEL_ID = "birthday_reminders"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    internal const val MAX_TRACKED_PEOPLE = 40
    private const val TAG = "ReminderScheduler"
    private const val PREFS_NAME = "birthday_reminder_cache"
    private const val KEY_PLANNED_REMINDERS = "planned_reminders_json"
    private const val KEY_SCHEDULED_CODES = "scheduled_request_codes"

    private val json = Json { ignoreUnknownKeys = true }

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Birthday reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Upcoming birthday nudges (7d, 2d, 1d, and day-of reminders)."
        }
        manager.createNotificationChannel(channel)
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun postNotification(context: Context, id: Int, title: String, body: String) {
        ensureNotificationChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS permission missing; notification skipped.", e)
        }
    }

    /**
     * Pure helper that computes upcoming reminders sorted by soonest birthday first.
     * Exposed for deterministic JVM / Robolectric testing.
     */
    fun planReminders(
        people: List<Person>,
        settings: UserSettings,
        now: Instant = Instant.now(),
    ): List<PlannedReminder> {
        if (!settings.remindersEnabled) return emptyList()
        val prioritized = people
            .filter { !it.isDeleted && it.hasResolvableBirthday }
            .mapNotNull { person ->
                val occurrence = BirthdayEngine.nextOccurrence(person, settings.userTimezone, now)
                    ?: return@mapNotNull null
                person to occurrence
            }
            .sortedWith(compareBy({ it.second.second }, { it.first.name.lowercase() }))
            .take(MAX_TRACKED_PEOPLE)

        val planned = mutableListOf<PlannedReminder>()
        prioritized.forEach { (person, occurrence) ->
            val (nextDate, _) = occurrence
            val zone = BirthdayEngine.resolveZoneId(person.timezone, settings.userTimezone)

            ReminderKind.entries.forEach { kind ->
                if (!settings.isKindEnabled(kind)) return@forEach
                val triggerDate = nextDate.minusDays(kind.daysBefore.toLong())
                var triggerTime = LocalTime.of(
                    settings.reminderHour.coerceIn(0, 23),
                    settings.reminderMinute.coerceIn(0, 59),
                )
                val minuteOfDay = triggerTime.hour * 60 + triggerTime.minute

                var adjustedDate = triggerDate
                if (settings.quietHours.containsMinute(minuteOfDay)) {
                    if (!settings.quietHours.deferToEnd) return@forEach
                    val endH = (settings.quietHours.endMinutes / 60).coerceIn(0, 23)
                    val endM = (settings.quietHours.endMinutes % 60).coerceIn(0, 59)
                    val endTime = LocalTime.of(endH, endM)
                    if (endTime.isBefore(triggerTime)) {
                        adjustedDate = adjustedDate.plusDays(1)
                    }
                    triggerTime = endTime
                }

                val triggerInstant = LocalDateTime.of(adjustedDate, triggerTime)
                    .atZone(zone)
                    .toInstant()
                if (!triggerInstant.isAfter(now)) return@forEach

                val reqCode = ("${person.id}_${kind.wire}").hashCode()
                val title = when (kind) {
                    ReminderKind.BIRTHDAY -> "Today is ${person.name}'s birthday"
                    ReminderKind.READY -> "${person.name}'s birthday is tomorrow"
                    ReminderKind.PREPARE -> "2 days until ${person.name}'s birthday"
                    ReminderKind.APPROACHING -> "${person.name}'s birthday is in 1 week"
                }
                val body = when (kind) {
                    ReminderKind.BIRTHDAY -> "Open Birthday Autopilot to review and send your greeting."
                    ReminderKind.READY -> "Give your draft a quick check so it's ready to send."
                    ReminderKind.PREPARE -> "Draft a personalized birthday message now."
                    ReminderKind.APPROACHING -> "Plan ahead with a thoughtful note or greeting."
                }
                planned.add(
                    PlannedReminder(
                        requestCode = reqCode,
                        triggerEpochMillis = triggerInstant.toEpochMilli(),
                        title = title,
                        body = body,
                    ),
                )
            }
        }
        return planned
    }

    fun scheduleAll(
        context: Context,
        people: List<Person>,
        settings: UserSettings,
        now: Instant = Instant.now(),
    ) {
        ensureNotificationChannel(context)
        cancelAll(context, clearCache = false)
        if (!settings.remindersEnabled) {
            clearCache(context)
            return
        }
        val planned = planReminders(people, settings, now)
        applyAlarmsAndCache(context, planned)
    }

    fun rescheduleFromCache(context: Context, now: Instant = Instant.now()) {
        ensureNotificationChannel(context)
        val cached = readCache(context)
        if (cached.isEmpty()) return
        val futureOnly = cached.filter { it.triggerEpochMillis > now.toEpochMilli() }
        if (futureOnly.isEmpty()) {
            clearCache(context)
            return
        }
        applyAlarmsAndCache(context, futureOnly)
    }

    fun cancelAll(context: Context, clearCache: Boolean = true) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingCodes = prefs.getStringSet(KEY_SCHEDULED_CODES, emptySet()).orEmpty()
        existingCodes.forEach { codeStr ->
            val code = codeStr.toIntOrNull() ?: return@forEach
            val intent = Intent(context, BirthdayReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
        if (clearCache) {
            prefs.edit().clear().commit()
        } else {
            prefs.edit().remove(KEY_SCHEDULED_CODES).commit()
        }
    }

    fun clearCache(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    internal fun readCache(context: Context): List<PlannedReminder> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PLANNED_REMINDERS, null)
            ?: return emptyList()
        return try {
            json.decodeFromString<List<PlannedReminder>>(raw)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read reminder cache; resetting.", e)
            emptyList()
        }
    }

    private fun applyAlarmsAndCache(context: Context, planned: List<PlannedReminder>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactAllowed = canScheduleExactAlarms(context)
        val scheduledCodes = mutableSetOf<String>()

        planned.forEach { reminder ->
            val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, reminder.title)
                putExtra(EXTRA_BODY, reminder.body)
                putExtra(EXTRA_NOTIFICATION_ID, reminder.requestCode)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reminder.requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            try {
                if (exactAllowed) {
                    am.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerEpochMillis,
                        pi,
                    )
                } else {
                    am.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerEpochMillis,
                        pi,
                    )
                }
                scheduledCodes.add(reminder.requestCode.toString())
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm denied; using inexact alarm.", e)
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerEpochMillis,
                    pi,
                )
                scheduledCodes.add(reminder.requestCode.toString())
            }
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLANNED_REMINDERS, json.encodeToString(planned))
            .putStringSet(KEY_SCHEDULED_CODES, scheduledCodes)
            .commit()
    }
}
