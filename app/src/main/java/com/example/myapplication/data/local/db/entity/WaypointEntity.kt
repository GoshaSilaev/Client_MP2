package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "waypoints",
    foreignKeys = [
        ForeignKey(
            entity = RouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routeId"])]
)
data class WaypointEntity(
    @PrimaryKey val id: String,
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: Long?,
    val estimatedDepartureTime: Long? = null,
    val orderIndex: Int
)
