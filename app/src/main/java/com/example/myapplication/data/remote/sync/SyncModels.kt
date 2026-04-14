package com.example.myapplication.data.remote.sync

import com.google.gson.annotations.SerializedName

data class RouteSyncDto(
    @SerializedName("id") val id: String,
    @SerializedName("route_name") val routeName: String,
    @SerializedName("route_type") val routeType: String,
    @SerializedName("total_distance") val totalDistance: Float,
    @SerializedName("created_at") val createdAt: Long,
    @SerializedName("updated_at") val updatedAt: Long,
    @SerializedName("waypoints") val waypoints: List<WaypointSyncDto>
)

data class WaypointSyncDto(
    @SerializedName("id") val id: String,
    @SerializedName("route_id") val routeId: String,
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("point_name") val pointName: String,
    @SerializedName("estimated_arrival_time") val estimatedArrivalTime: Long?,
    @SerializedName("order_index") val orderIndex: Int
)

data class SyncRequestDto(
    @SerializedName("last_sync_timestamp") val lastSyncTimestamp: Long,
    @SerializedName("routes") val routes: List<RouteSyncDto>
)

data class SyncResponseDto(
    @SerializedName("success") val success: Boolean,
    @SerializedName("timestamp") val timestamp: Long,
    @SerializedName("routes") val routes: List<RouteSyncDto>
)
