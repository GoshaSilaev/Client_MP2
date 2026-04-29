package com.example.myapplication.data.remote.api

import com.example.myapplication.data.remote.dto.SyncDeleteRoutesResponseDto
import com.example.myapplication.data.remote.dto.SyncPushRoutesResponseDto
import com.example.myapplication.data.remote.dto.SyncRouteDeleteRequestDto
import com.example.myapplication.data.remote.dto.SyncRouteUpsertRequestDto
import com.example.myapplication.data.remote.dto.SyncRoutesResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface SyncApi {
    @GET("api/sync/routes")
    suspend fun getRoutes(@Query("updatedAfter") updatedAfter: String? = null): SyncRoutesResponseDto

    @POST("api/sync/routes/push")
    suspend fun pushRoutes(
        @Body request: List<SyncRouteUpsertRequestDto>
    ): SyncPushRoutesResponseDto

    @POST("api/sync/routes/delete")
    suspend fun deleteRoutes(
        @Body request: List<SyncRouteDeleteRequestDto>
    ): SyncDeleteRoutesResponseDto
}
