package com.example.myapplication.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.myapplication.data.local.db.entity.RouteEntity

@Dao
interface RouteDao {
    @Query("SELECT * FROM routes WHERE userId = :userId ORDER BY updatedAt DESC")
    suspend fun getRoutesByUserId(userId: String): List<RouteEntity>

    @Query("SELECT * FROM routes WHERE userId = :userId AND id = :routeId LIMIT 1")
    suspend fun getRouteById(userId: String, routeId: String): RouteEntity?

    @Query("SELECT * FROM routes WHERE userId = :userId AND remoteId = :remoteId LIMIT 1")
    suspend fun getRouteByRemoteId(userId: String, remoteId: String): RouteEntity?

    @Query("SELECT routeType FROM routes WHERE id = :routeId LIMIT 1")
    suspend fun getRouteTypeById(routeId: String): String?

    @Query("SELECT COUNT(*) FROM routes WHERE userId = :userId")
    suspend fun getRouteCountByUserId(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(route: RouteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(routes: List<RouteEntity>)

    @Query("UPDATE routes SET updatedAt = :updatedAt WHERE id = :routeId")
    suspend fun touchRoute(routeId: String, updatedAt: Long)

    @Query("DELETE FROM routes WHERE userId = :userId AND id = :routeId")
    suspend fun deleteByUserIdAndRouteId(userId: String, routeId: String)
}
