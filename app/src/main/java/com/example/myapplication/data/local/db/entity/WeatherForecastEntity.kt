package com.example.myapplication.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "weather_forecasts",
    foreignKeys = [
        ForeignKey(
            entity = WaypointEntity::class,
            parentColumns = ["id"],
            childColumns = ["waypointId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["waypointId"])]
)
data class WeatherForecastEntity(
    @PrimaryKey val id: String,
    val waypointId: String,
    val forecastTime: Long,
    val temperatureC: Double?,
    val windSpeedMs: Double?,
    val windDirectionDeg: Int?,
    val precipitationProbabilityPct: Int?,
    val precipitationIntensityMmH: Double?,
    val pressureHpa: Double?,
    val waveHeightM: Double?,
    val wavePeriodSeconds: Double?,
    val sourceType: String,
    val sourceName: String?,
    val lastUpdated: Long,
    val conditionStatus: String,
    val statusExplanation: String?,
    val isPartialData: Boolean,
    val partialDataExplanation: String?
)
