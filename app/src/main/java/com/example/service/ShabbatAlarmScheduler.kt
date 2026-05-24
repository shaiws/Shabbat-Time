package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.db.ShabbatEvent
import com.example.receiver.ShabbatAlarmReceiver

object ShabbatAlarmScheduler {
    const val PREFS_NAME = "shabbat_prefs"
    const val KEY_ALERT_ENABLED = "alert_enabled"
    const val KEY_ALERT_OFFSET = "alert_offset"
    const val KEY_SELECTED_CITY = "selected_city_geonameid"

    fun scheduleNextAlarm(context: Context, upcomingEvents: List<ShabbatEvent>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean(KEY_ALERT_ENABLED, true)
        val offsetMinutes = prefs.getInt(KEY_ALERT_OFFSET, 20) // default 20 minutes before

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Cancel existing pending intent
        val cancelIntent = Intent(context, ShabbatAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)

        if (!isEnabled) {
            Log.d("ShabbatAlarmScheduler", "Alerts are disabled by user. Extant alarms cancelled.")
            return
        }

        // Find the earliest upcoming candle lighting event in the future
        val nextCandleLighting = upcomingEvents
            .filter { it.category == "candles" && it.epochTime > System.currentTimeMillis() }
            .minByOrNull { it.epochTime }

        if (nextCandleLighting == null) {
            Log.d("ShabbatAlarmScheduler", "No future candle lighting events available to schedule.")
            return
        }

        val alarmTime = nextCandleLighting.epochTime - (offsetMinutes * 60 * 1000)
        if (alarmTime <= System.currentTimeMillis()) {
            Log.d("ShabbatAlarmScheduler", "Calculated alarm time is in the past ($alarmTime), skipping scheduling.")
            return
        }

        // Build notification display text
        val timeString = nextCandleLighting.title.substringAfter(":") .trim()
        val detailIntent = Intent(context, ShabbatAlarmReceiver::class.java).apply {
            putExtra("title", "Shabbat is coming!")
            putExtra("message", "Candle lighting in $offsetMinutes minutes (at $timeString)")
        }

        val flag = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val scheduledPendingIntent = PendingIntent.getBroadcast(context, 1001, detailIntent, flag)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        alarmTime,
                        scheduledPendingIntent
                    )
                    Log.d("ShabbatAlarmScheduler", "Successfully scheduled EXACT alarm for $offsetMinutes mins before at $alarmTime")
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        alarmTime,
                        scheduledPendingIntent
                    )
                    Log.d("ShabbatAlarmScheduler", "Exact alarms not allowed. Scheduled INEXACT alarm at $alarmTime")
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    alarmTime,
                    scheduledPendingIntent
                )
                Log.d("ShabbatAlarmScheduler", "Legacy API exact alarm scheduled at $alarmTime")
            }
        } catch (e: SecurityException) {
            Log.e("ShabbatAlarmScheduler", "Exact alarm exception, falling back to inexact.", e)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alarmTime,
                scheduledPendingIntent
            )
        }
    }
}
