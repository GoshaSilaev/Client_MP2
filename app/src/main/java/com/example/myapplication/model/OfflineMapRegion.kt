package com.example.myapplication.model

data class OfflineMapRegion(
    val id: String,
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
