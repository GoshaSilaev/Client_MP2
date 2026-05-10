package com.example.myapplication.data.offline

import com.example.myapplication.model.OfflineMapRegion
import kotlinx.coroutines.flow.Flow

interface OfflineMapRegionRepository {
    val regions: Flow<List<OfflineMapRegion>>

    suspend fun getRegion(regionId: String): OfflineMapRegion?

    suspend fun saveRegion(region: OfflineMapRegion)

    suspend fun deleteRegion(regionId: String)
}
