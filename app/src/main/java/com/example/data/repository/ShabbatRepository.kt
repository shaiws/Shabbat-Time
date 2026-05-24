package com.example.data.repository

import android.util.Log
import com.example.data.api.HebcalApiService
import com.example.data.db.ShabbatEvent
import com.example.data.db.ShabbatEventDao
import kotlinx.coroutines.flow.Flow

class ShabbatRepository(
    private val apiService: HebcalApiService,
    private val shabbatEventDao: ShabbatEventDao
) {

    fun getCachedEvents(geonameid: Int): Flow<List<ShabbatEvent>> {
        return shabbatEventDao.getEventsForCity(geonameid)
    }

    suspend fun refreshEvents(geonameid: Int, lg: String = "s") {
        try {
            Log.d("ShabbatRepository", "Refreshing Shabbat events from API for geonameid: $geonameid with language $lg")
            // Fetch current month events to populate upcoming calendar and holidays
            val responseCurrentMonth = apiService.getMonthlyTimes(geonameid = geonameid, lg = lg)
            val events = responseCurrentMonth.items.map { item ->
                ShabbatEvent.fromApi(geonameid, item)
            }

            if (events.isNotEmpty()) {
                // Keep the database clean for this city and insert refreshed list
                shabbatEventDao.clearEventsForCity(geonameid)
                shabbatEventDao.insertEvents(events)
                Log.d("ShabbatRepository", "Successfully cached ${events.size} events")
            }
        } catch (e: Exception) {
            Log.e("ShabbatRepository", "Failed to refresh events", e)
            throw e
        }
    }

    suspend fun getUpcomingCandleLightings(geonameid: Int, systemTime: Long): List<ShabbatEvent> {
        return shabbatEventDao.getUpcomingCandleLightings(geonameid, systemTime)
    }

    suspend fun getAllUpcomingCandleLightings(systemTime: Long): List<ShabbatEvent> {
        return shabbatEventDao.getAllUpcomingCandleLightings(systemTime)
    }

    suspend fun clearOldEvents(systemTime: Long) {
        shabbatEventDao.clearOldEvents(systemTime)
    }
}
