package com.aistudio.birthdayautopilot

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.QuietHours
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.reminders.BootRescheduleReceiver
import com.aistudio.birthdayautopilot.reminders.ReminderAlarmScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderAlarmSchedulerTest {

    @Test
    fun `planReminders prioritizes soonest 40 contacts and respects quiet hours`() {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        val people = (1..50).map { i ->
            Person(
                id = "p_$i",
                name = "Person $i",
                birthdayMonth = if (i <= 28) 2 else 11,
                birthdayDay = if (i <= 28) i else (i - 28),
                timezone = "UTC",
            )
        }
        val settings = UserSettings(
            remindersEnabled = true,
            approachingEnabled = false,
            prepareEnabled = false,
            readyEnabled = false,
            birthdayEnabled = true,
            reminderHour = 6, // inside default quiet hours 22:00-08:00
            reminderMinute = 0,
            quietHours = QuietHours(enabled = true, startMinutes = 22 * 60, endMinutes = 8 * 60, deferToEnd = true),
            userTimezone = "UTC",
        )
        val planned = ReminderAlarmScheduler.planReminders(people, settings, now)
        assertEquals(ReminderAlarmScheduler.MAX_TRACKED_PEOPLE, planned.size)
        // Must include Feb 1 (soonest), not Nov 22 (50th)
        assertTrue(planned.any { it.title.contains("Person 1'") })
        assertTrue(planned.none { it.title.contains("Person 50'") })
        // Quiet-hour deferral moves 06:00 UTC to 08:00 UTC
        val firstTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(planned.first().triggerEpochMillis), ZoneId.of("UTC"))
        assertEquals(8, firstTime.hour)
        assertEquals(0, firstTime.minute)

        // With deferToEnd = false, quiet-hour alerts are suppressed completely
        val suppressed = ReminderAlarmScheduler.planReminders(
            people.take(3),
            settings.copy(quietHours = settings.quietHours.copy(deferToEnd = false)),
            now,
        )
        assertTrue(suppressed.isEmpty())
    }

    @Test
    fun `scheduleAll creates notification channel caches alarms and cancelAll clears them`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = Instant.now()
        val futureBirthday = LocalDate.now(ZoneOffset.UTC).plusDays(30)
        val person = Person(
            id = "alice",
            name = "Alice",
            birthdayMonth = futureBirthday.monthValue,
            birthdayDay = futureBirthday.dayOfMonth,
            timezone = "UTC",
        )
        val settings = UserSettings(remindersEnabled = true, userTimezone = "UTC")

        ReminderAlarmScheduler.scheduleAll(context, listOf(person), settings, now)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(nm.getNotificationChannel(ReminderAlarmScheduler.CHANNEL_ID))
        assertEquals(4, ReminderAlarmScheduler.readCache(context).size)

        // Boot receiver reschedules cleanly from cache
        BootRescheduleReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(4, ReminderAlarmScheduler.readCache(context).size)

        ReminderAlarmScheduler.cancelAll(context)
        assertTrue(ReminderAlarmScheduler.readCache(context).isEmpty())
    }
}
