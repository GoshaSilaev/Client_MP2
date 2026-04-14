package com.example.myapplication.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "temperature_2m,relative_humidity_2m,precipitation_probability,wind_speed_10m,wind_direction_10m,surface_pressure"
    ): OpenMeteoResponse
}
