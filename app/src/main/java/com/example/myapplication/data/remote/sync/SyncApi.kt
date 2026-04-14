package com.example.myapplication.data.remote.sync

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface SyncApi {
    @POST("/api/v1/sync")
    suspend fun syncRoutes(
        @Header("Authorization") token: String,
        @Body request: SyncRequestDto
    ): Response<SyncResponseDto>
}
