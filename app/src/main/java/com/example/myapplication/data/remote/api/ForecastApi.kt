package com.example.myapplication.data.remote.api

import com.example.myapplication.data.remote.dto.ForecastByWaypointsRequestDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import retrofit2.http.Body
import retrofit2.http.POST

interface ForecastApi {
    @POST("api/forecast/by-waypoints")
    suspend fun requestByWaypoints(
        @Body request: ForecastByWaypointsRequestDto
    ): List<WaypointForecastResponseDto>
}
