package com.example.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HebcalResponse(
    @Json(name = "title") val title: String,
    @Json(name = "location") val location: HebcalLocation,
    @Json(name = "items") val items: List<HebcalItem>
)

@JsonClass(generateAdapter = true)
data class HebcalLocation(
    @Json(name = "title") val title: String,
    @Json(name = "city") val city: String,
    @Json(name = "tzid") val tzid: String,
    @Json(name = "geonameid") val geonameid: Int
)

@JsonClass(generateAdapter = true)
data class HebcalItem(
    @Json(name = "title") val title: String,
    @Json(name = "date") val date: String, // format: ISO like "2026-05-22T18:55:00+03:00" or simple date "2026-05-23"
    @Json(name = "category") val category: String, // e.g. "candles", "havdalah", "parashat", "holiday"
    @Json(name = "hebrew") val hebrew: String?,
    @Json(name = "memo") val memo: String? = null,
    @Json(name = "link") val link: String? = null
)
