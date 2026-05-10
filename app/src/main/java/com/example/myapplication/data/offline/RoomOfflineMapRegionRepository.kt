package com.example.myapplication.data.offline

import com.example.myapplication.data.local.db.dao.OfflineMapRegionDao
import com.example.myapplication.data.local.db.entity.OfflineMapRegionEntity
import com.example.myapplication.model.OfflineMapRegion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomOfflineMapRegionRepository(
    private val dao: OfflineMapRegionDao
) : OfflineMapRegionRepository {

    override val regions: Flow<List<OfflineMapRegion>> =
        dao.observeRegions().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getRegion(regionId: String): OfflineMapRegion? {
        return dao.getRegionById(regionId)?.toDomain()
    }

    override suspend fun saveRegion(region: OfflineMapRegion) {
        dao.upsert(region.toEntity())
    }

    override suspend fun deleteRegion(regionId: String) {
        dao.deleteById(regionId)
    }
}

private fun OfflineMapRegionEntity.toDomain(): OfflineMapRegion {
    return OfflineMapRegion(
        id = id,
        name = name,
        tileSource = tileSource,
        north = north,
        east = east,
        south = south,
        west = west,
        minZoom = minZoom,
        maxZoom = maxZoom,
        tileCount = tileCount,
        downloadedTileCount = downloadedTileCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastDownloadedAt = lastDownloadedAt
    )
}

private fun OfflineMapRegion.toEntity(): OfflineMapRegionEntity {
    return OfflineMapRegionEntity(
        id = id,
        name = name,
        tileSource = tileSource,
        north = north,
        east = east,
        south = south,
        west = west,
        minZoom = minZoom,
        maxZoom = maxZoom,
        tileCount = tileCount,
        downloadedTileCount = downloadedTileCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastDownloadedAt = lastDownloadedAt
    )
}
