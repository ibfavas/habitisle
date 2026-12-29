package com.ibfavas.habitisle

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.daysUntil
import java.time.ZonedDateTime

internal const val REMINDER_CHANNEL = "habit_reminders"
private const val REMIND = "com.ibfavas.habitisle.REMIND"
private const val MIDNIGHT = "com.ibfavas.habitisle.MIDNIGHT"
private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

internal fun Context.readCalendar(): Goals =
    fileStorage(filesDir.absolutePath).read()?.let(::readGoals) ?: Goals(1, emptyList(), null)

internal fun Context.checkInIntent(id: String?): Intent =
    Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (id != null) {
            putExtra(EXTRA_GOAL_ID, id)
            putExtra(EXTRA_OPEN_CHECKIN, true)
            data = Uri.Builder().scheme("habitisle").authority("checkin").appendPath(id).build()
        }
    }

private val calendarScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
private val calendarLock = Mutex()

// Serialize activity commits, widget updates and broadcasts. Always read the latest atomic save.
internal fun Context.calendarChanged(removed: Set<String> = emptySet(), event: Intent? = null,
                                     pending: BroadcastReceiver.PendingResult? = null) {
    val app = applicationContext
    calendarScope.launch {
        try {
            calendarLock.withLock { app.reconcile(app.readCalendar(), removed, event) }
        } catch (e: Exception) {
            Log.e("HabitIsle", "Could not refresh reminders or widget", e)
        } finally {
            pending?.finish()
        }
    }
}

private fun Context.reminderAlarm(id: String, trigger: ZonedDateTime? = null): PendingIntent {
    val intent = Intent(this, ReminderReceiver::class.java).setAction(REMIND)
        .setData(Uri.Builder().scheme("habitisle").authority("reminder").appendPath(id).build())
        .putExtra(EXTRA_GOAL_ID, id)
    if (trigger != null) intent.putExtra("date", trigger.toLocalDate().toString())
    // Unique data keeps IDs with colliding string hashes independent.
    return PendingIntent.getBroadcast(this, id.hashCode(), intent, FLAGS)
}

internal fun Context.scheduleMidnight() {
    val now = ZonedDateTime.now()
    val trigger = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    val intent = Intent(this, ReminderBootReceiver::class.java).setAction(MIDNIGHT)
    getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC,
        trigger.toInstant().toEpochMilli(), PendingIntent.getBroadcast(this, 0, intent, FLAGS))
}

private suspend fun Context.reconcile(goals: Goals, removed: Set<String>, event: Intent?) {
    val alarms = getSystemService(AlarmManager::class.java)
    val notifications = getSystemService(NotificationManager::class.java)
    if (Build.VERSION.SDK_INT >= 26) {
        notifications.createNotificationChannel(NotificationChannel(REMINDER_CHANNEL, "Habit reminders",
            NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Daily goal check-in reminders" })
    }
    fun cancel(id: String) {
        alarms.cancel(reminderAlarm(id))
        notifications.cancel(id, 1)
    }
    removed.forEach(::cancel)
    val now = ZonedDateTime.now()
    val day = goals.effectiveDate(BuildConfig.DEBUG)
    val firedId = event?.takeIf { it.action == REMIND }?.getStringExtra(EXTRA_GOAL_ID)
    val targets = when (event?.action) {
        MIDNIGHT, Intent.ACTION_DATE_CHANGED -> emptyList()
        REMIND -> goals.worlds.filter { it.id == firedId }
        else -> goals.worlds
    }
    for (goal in targets) {
        if (!goal.reminderEnabled || goal.archived || goal.finished(day)) {
            cancel(goal.id)
            continue
        }
        val logged = goal.loggedToday(day)
        if (logged) notifications.cancel(goal.id, 1)
        val time = now.toLocalDate().atTime(goal.reminderHour, goal.reminderMinute)
        val due = firedId != null && event.getStringExtra("date") == now.toLocalDate().toString()
        val next = if (due || logged || !time.atZone(now.zone).isAfter(now))
            time.plusDays(1).atZone(now.zone) else time.atZone(now.zone)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), reminderAlarm(goal.id, next))
        if (due && !logged) {
            val number = checkNotNull(goal.startDate).daysUntil(day) + 1
            if (number > 0) postReminder(goal, number)
        }
    }
    publishWidget(goals)
}

private fun Context.postReminder(goal: GoalWorld, number: Int) {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) return
    val open = PendingIntent.getActivity(this, goal.id.hashCode(), checkInIntent(goal.id), FLAGS)
    val notification = NotificationCompat.Builder(this, REMINDER_CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_monochrome)
        .setContentTitle(goal.title).setContentText("Day $number is ready on your island.")
        .setContentIntent(open).setAutoCancel(true).build()
    getSystemService(NotificationManager::class.java).notify(goal.id, 1, notification)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == REMIND) context.calendarChanged(event = intent, pending = goAsync())
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.calendarChanged(event = intent, pending = goAsync())
    }
}
