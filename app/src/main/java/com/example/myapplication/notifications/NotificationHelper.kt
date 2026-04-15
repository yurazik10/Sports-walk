package com.example.myapplication.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.myapplication.data.model.Event
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object NotificationHelper {

    const val CHANNEL_ID = "workout_reminders"
    const val CHANNEL_NAME = "Напоминания о тренировках"

    private const val FRIEND_EVENTS_PREFS = "friend_event_notifications"
    private const val KEY_PRIMED = "primed"
    private const val KEY_SEEN_EVENT_IDS = "seen_ids"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Уведомления о предстоящих сборах"
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    fun scheduleReminder(context: Context, event: Event, minutesBefore: Int) {
        val triggerMillis = event.startTime
            .minusMinutes(minutesBefore.toLong())
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        if (triggerMillis <= System.currentTimeMillis()) return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_EVENT_ID, event.id)
            putExtra(AlarmReceiver.EXTRA_GROUND_TITLE, event.groundTitle)
            putExtra(
                AlarmReceiver.EXTRA_START_TIME,
                event.startTime.format(DateTimeFormatter.ofPattern("HH:mm"))
            )
            putExtra(AlarmReceiver.EXTRA_MINUTES_BEFORE, minutesBefore)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            event.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.set(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    fun cancelReminder(context: Context, eventId: String) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            eventId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
    }

    fun notifyFriendCreatedEvent(context: Context, event: Event, friendName: String) {
        val text = "$friendName создал(а) новый сбор: ${event.groundTitle}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Новый сбор у друга")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        context.getSystemService(NotificationManager::class.java)
            .notify(("friend_event_${event.id}").hashCode(), notification)
    }

    fun notifyAboutNewFriendEvents(
        context: Context,
        events: List<Event>,
        friendNamesById: Map<String, String>,
        currentUserId: String,
        notificationsEnabled: Boolean
    ) {
        val prefs = context.getSharedPreferences(FRIEND_EVENTS_PREFS, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_SEEN_EVENT_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val currentIds = events.mapTo(mutableSetOf()) { it.id }
        val primed = prefs.getBoolean(KEY_PRIMED, false)

        if (!primed) {
            prefs.edit()
                .putBoolean(KEY_PRIMED, true)
                .putStringSet(KEY_SEEN_EVENT_IDS, currentIds)
                .apply()
            return
        }

        val newEvents = events.filter { event ->
            event.id !in seen &&
                event.creatorUid != currentUserId &&
                friendNamesById.containsKey(event.creatorUid)
        }

        if (notificationsEnabled) {
            newEvents.forEach { event ->
                notifyFriendCreatedEvent(
                    context = context,
                    event = event,
                    friendName = friendNamesById[event.creatorUid] ?: "Друг"
                )
            }
        }

        val updatedSeen = seen.apply {
            addAll(currentIds)
            if (size > 2000) {
                clear()
                addAll(currentIds.take(500))
            }
        }
        prefs.edit().putStringSet(KEY_SEEN_EVENT_IDS, updatedSeen).apply()
    }

    fun resetFriendEventTracking(context: Context) {
        context.getSharedPreferences(FRIEND_EVENTS_PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
