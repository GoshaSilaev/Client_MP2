package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "offline_map_regions",
    indices = [
        Index(value = ["updatedAt"])
    ]
)
data class OfflineMapRegionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val tileSource: String,
    val north: Double,
    val east: Double,
    val south: Double,
    val west: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int,
    val downloadedTileCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val lastDownloadedAt: Long?
)
