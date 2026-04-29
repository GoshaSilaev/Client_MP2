package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "route_deletions",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["remoteRouteId"])
    ]
)
data class RouteDeletionEntity(
    @PrimaryKey val clientRouteId: String,
    val userId: String,
    val remoteRouteId: String,
    val baseUpdatedAt: Long,
    val deletedAt: Long
)
