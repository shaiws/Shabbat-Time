package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.db.AppDatabase
import com.example.service.ShabbatAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "Device reboot finished, rescheduling upcoming alarms...")
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(appContext)
                    val dao = db.shabbatEventDao()
                    val currentTime = System.currentTimeMillis()
                    val upcomingCandles = dao.getAllUpcomingCandleLightings(currentTime)
                    if (upcomingCandles.isNotEmpty()) {
                        ShabbatAlarmScheduler.scheduleNextAlarm(appContext, upcomingCandles)
                        Log.d("BootReceiver", "Successfully rescheduled alert for the upcoming Shabbat from local cache.")
                    } else {
                        Log.d("BootReceiver", "No upcoming candle-lighting events found in cache on boot.")
                    }
                } catch (e: Exception) {
                    Log.e("BootReceiver", "Error occurred while rescheduling on boot", e)
                }
            }
        }
    }
}
