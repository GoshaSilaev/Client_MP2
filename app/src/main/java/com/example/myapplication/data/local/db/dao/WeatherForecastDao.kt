package com.example.myapplication.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity

@Dao
interface WeatherForecastDao {
    @Query("SELECT * FROM weather_forecasts WHERE waypointId = :waypointId")
    suspend fun getByWaypointId(waypointId: String): List<WeatherForecastEntity>

    @Query(
        """
            SELECT wf.* FROM weather_forecasts wf
            INNER JOIN waypoints wp ON wp.id = wf.waypointId
            WHERE wp.routeId = :routeId
        """
    )
    suspend fun getByRouteId(routeId: String): List<WeatherForecastEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WeatherForecastEntity>)

    @Query("DELETE FROM weather_forecasts WHERE waypointId = :waypointId")
    suspend fun deleteByWaypointId(waypointId: String)

    @Query("DELETE FROM weather_forecasts WHERE waypointId IN (:waypointIds)")
    suspend fun deleteByWaypointIds(waypointIds: List<String>)
}
