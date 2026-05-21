package com.example.myapplication.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity

@Dao
interface RouteDeletionDao {
    @Query("SELECT * FROM route_deletions WHERE userId = :userId ORDER BY deletedAt ASC")
    suspend fun getByUserId(userId: String): List<RouteDeletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(deletion: RouteDeletionEntity)

    @Query("DELETE FROM route_deletions WHERE userId = :userId AND clientRouteId = :clientRouteId")
    suspend fun deleteByUserIdAndClientRouteId(userId: String, clientRouteId: String)

    @Query("DELETE FROM route_deletions WHERE userId = :userId AND remoteRouteId = :remoteRouteId")
    suspend fun deleteByUserIdAndRemoteRouteId(userId: String, remoteRouteId: String)
}
