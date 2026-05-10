package com.example.myapplication.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.myapplication.data.local.db.entity.OfflineMapRegionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineMapRegionDao {
    @Query("SELECT * FROM offline_map_regions ORDER BY updatedAt DESC")
    fun observeRegions(): Flow<List<OfflineMapRegionEntity>>

    @Query("SELECT * FROM offline_map_regions ORDER BY updatedAt DESC")
    suspend fun getRegions(): List<OfflineMapRegionEntity>

    @Query("SELECT * FROM offline_map_regions WHERE id = :regionId LIMIT 1")
    suspend fun getRegionById(regionId: String): OfflineMapRegionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(region: OfflineMapRegionEntity)

    @Query("DELETE FROM offline_map_regions WHERE id = :regionId")
    suspend fun deleteById(regionId: String)
}
