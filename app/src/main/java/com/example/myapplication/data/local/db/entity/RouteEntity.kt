package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.myapplication.model.GeoPoint

@Entity(
    tableName = "routes",
    indices = [Index(value = ["userId"])]
)
data class RouteEntity(
    @PrimaryKey val id: String,
    val userId: String?,
    val routeName: String,
    val geometry: List<GeoPoint>,
    val totalDistance: Double,
    val routeType: String,
    val createdAt: Long,
    val updatedAt: Long
)
