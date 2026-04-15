package com.example.myapplication.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_EVENT_ID      = "event_id"
        const val EXTRA_GROUND_TITLE  = "ground_title"
        const val EXTRA_START_TIME    = "start_time"
        const val EXTRA_MINUTES_BEFORE = "minutes_before"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val groundTitle    = intent.getStringExtra(EXTRA_GROUND_TITLE) ?: "Тренировка"
        val startTime      = intent.getStringExtra(EXTRA_START_TIME)   ?: ""
        val minutesBefore  = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 30)
        val eventId        = intent.getStringExtra(EXTRA_EVENT_ID)     ?: "0"

        val bodyText = when {
            minutesBefore >= 60 -> "Начало через ${minutesBefore / 60} ч — $groundTitle"
            else                -> "Начало через $minutesBefore мин — $groundTitle в $startTime"
        }

        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("⏱ Скоро тренировка!")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        context.getSystemService(NotificationManager::class.java)
            .notify(eventId.hashCode(), notification)
    }
}
