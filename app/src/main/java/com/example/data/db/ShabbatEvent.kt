package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Entity(tableName = "shabbat_events")
data class ShabbatEvent(
    @PrimaryKey val id: String, // format: geonameid_category_date
    val geonameid: Int,
    val title: String,
    val date: String,
    val category: String,
    val hebrew: String?,
    val memo: String?,
    val link: String?,
    val epochTime: Long // Epoch millis for quick date/time sorting and Alarm scheduling
) {
    companion object {
        fun fromApi(geonameid: Int, apiItem: com.example.data.api.HebcalItem): ShabbatEvent {
            val id = "${geonameid}_${apiItem.category}_${apiItem.date}"
            val epochTime = parseEpochTime(apiItem.date)
            return ShabbatEvent(
                id = id,
                geonameid = geonameid,
                title = apiItem.title,
                date = apiItem.date,
                category = apiItem.category,
                hebrew = apiItem.hebrew,
                memo = apiItem.memo,
                link = apiItem.link,
                epochTime = epochTime
            )
        }

        private fun parseEpochTime(dateStr: String): Long {
            return try {
                if (dateStr.contains("T")) {
                    // E.g., "2026-05-22T18:55:00+03:00" or similar
                    // Using SimpleDateFormat compatible with old API levels
                    // Replace +03:00 tail with timezone parsing
                    val normalized = dateStr.replace("([+-]\\d{2}):(\\d{2})$".toRegex(), "$1$2")
                    val df = if (normalized.contains(".")) {
                        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US)
                    } else {
                        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
                    }
                    df.timeZone = TimeZone.getTimeZone("Asia/Jerusalem")
                    df.parse(normalized)?.time ?: 0L
                } else {
                    // Just a date like "2026-05-23"
                    val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    df.timeZone = TimeZone.getTimeZone("Asia/Jerusalem")
                    df.parse(dateStr)?.time ?: 0L
                }
            } catch (e: Exception) {
                0L
            }
        }
    }
}
