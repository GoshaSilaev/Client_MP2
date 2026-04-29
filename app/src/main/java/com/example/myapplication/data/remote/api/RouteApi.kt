package com.example.myapplication.data.remote.api

import com.example.myapplication.data.remote.dto.CreateRouteRequestDto
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.UpdateRouteRequestDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface RouteApi {
    @GET("api/routes")
    suspend fun getRoutes(): List<RouteResponseDto>

    @POST("api/routes")
    suspend fun createRoute(@Body request: CreateRouteRequestDto): RouteResponseDto

    @GET("api/routes/{id}")
    suspend fun getRoute(@Path("id") routeId: String): RouteResponseDto

    @PUT("api/routes/{id}")
    suspend fun updateRoute(
        @Path("id") routeId: String,
        @Body request: UpdateRouteRequestDto
    ): RouteResponseDto

    @DELETE("api/routes/{id}")
    suspend fun deleteRoute(@Path("id") routeId: String)

    @POST("api/routes/{id}/forecast")
    suspend fun requestRouteForecast(@Path("id") routeId: String): List<WaypointForecastResponseDto>
}
