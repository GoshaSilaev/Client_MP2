package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.myapplication.model.GeoPoint

@Entity(
    tableName = "routes",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["remoteId"])
    ]
)
data class RouteEntity(
    @PrimaryKey val id: String,
    val userId: String?,
    val routeName: String,
    val geometry: List<GeoPoint>,
    val totalDistance: Double,
    val routeType: String,
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val remoteUpdatedAt: Long? = null,
    val syncClientId: String? = null
)
