package com.example.myapplication.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.myapplication.data.local.db.entity.WaypointEntity

data class WaypointCountByRouteId(
    val routeId: String,
    val count: Int
)

@Dao
interface WaypointDao {
    @Query("SELECT * FROM waypoints WHERE routeId = :routeId ORDER BY orderIndex ASC")
    suspend fun getWaypointsByRouteId(routeId: String): List<WaypointEntity>

    @Query("SELECT COUNT(*) FROM waypoints WHERE routeId = :routeId")
    suspend fun getWaypointCountByRouteId(routeId: String): Int

    @Query("SELECT routeId, COUNT(*) AS count FROM waypoints WHERE routeId IN (:routeIds) GROUP BY routeId")
    suspend fun getWaypointCountsByRouteIds(routeIds: List<String>): List<WaypointCountByRouteId>

    @Query("SELECT * FROM waypoints WHERE routeId = :routeId AND id = :waypointId LIMIT 1")
    suspend fun getWaypointByRouteIdAndId(routeId: String, waypointId: String): WaypointEntity?

    @Query("SELECT * FROM waypoints WHERE id = :waypointId LIMIT 1")
    suspend fun getWaypointById(waypointId: String): WaypointEntity?

    @Query("SELECT id FROM waypoints WHERE routeId = :routeId ORDER BY orderIndex ASC")
    suspend fun getWaypointIdsByRouteId(routeId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(waypoint: WaypointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(waypoints: List<WaypointEntity>)

    @Query("DELETE FROM waypoints WHERE routeId = :routeId AND id = :waypointId")
    suspend fun deleteByRouteIdAndWaypointId(routeId: String, waypointId: String)
}
