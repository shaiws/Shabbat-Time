package com.example.data.api

import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface HebcalApiService {

    @GET("shabbat")
    suspend fun getShabbatTimes(
        @Query("geonameid") geonameid: Int,
        @Query("cfg") cfg: String = "json",
        @Query("m") havdalahMinutes: Int = 50, // standard Havdalah in Israel is 50 minutes after sunset or customized
        @Query("b") candleLightingMinutes: Int = 40, // Jeruslam is 40, Tel Aviv is 20, Haifa 30. We let user configure or use defaults
        @Query("lg") lg: String = "s"
    ): HebcalResponse

    @GET("hebcal")
    suspend fun getMonthlyTimes(
        @Query("geonameid") geonameid: Int,
        @Query("year") year: String = "now",
        @Query("month") month: String = "now",
        @Query("cfg") cfg: String = "json",
        @Query("v") version: String = "1",
        @Query("c") candleLighting: String = "on",
        @Query("maj") majorHolidays: String = "on",
        @Query("min") minorHolidays: String = "on",
        @Query("lg") lg: String = "s"
    ): HebcalResponse

    companion object {
        private const val BASE_URL = "https://www.hebcal.com/"

        fun create(): HebcalApiService {
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(HebcalApiService::class.java)
        }
    }
}
