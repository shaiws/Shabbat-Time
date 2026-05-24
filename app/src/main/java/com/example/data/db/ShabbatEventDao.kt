package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShabbatEventDao {

    @Query("SELECT * FROM shabbat_events WHERE geonameid = :geonameid ORDER BY epochTime ASC, id ASC")
    fun getEventsForCity(geonameid: Int): Flow<List<ShabbatEvent>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<ShabbatEvent>)

    @Query("DELETE FROM shabbat_events WHERE geonameid = :geonameid")
    suspend fun clearEventsForCity(geonameid: Int)

    @Query("DELETE FROM shabbat_events WHERE epochTime < :currentTime AND category != 'candles'")
    suspend fun clearOldEvents(currentTime: Long)

    @Query("SELECT * FROM shabbat_events WHERE geonameid = :geonameid AND category = 'candles' AND epochTime > :currentTime ORDER BY epochTime ASC LIMIT 5")
    suspend fun getUpcomingCandleLightings(geonameid: Int, currentTime: Long): List<ShabbatEvent>

    @Query("SELECT * FROM shabbat_events WHERE category = 'candles' AND epochTime > :currentTime ORDER BY epochTime ASC")
    suspend fun getAllUpcomingCandleLightings(currentTime: Long): List<ShabbatEvent>
}
