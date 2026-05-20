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
    val forecastWindowStart: Long? = null,
    val forecastWindowEnd: Long? = null,
    val worstForecastTime: Long? = null,
    val temperatureC: Double?,
    val temperatureMinC: Double? = null,
    val temperatureMaxC: Double? = null,
    val windSpeedMs: Double?,
    val windSpeedMinMs: Double? = null,
    val windSpeedMaxMs: Double? = null,
    val windDirectionDeg: Int?,
    val precipitationProbabilityPct: Int?,
    val precipitationProbabilityMaxPct: Int? = null,
    val precipitationIntensityMmH: Double?,
    val precipitationIntensityMaxMmH: Double? = null,
    val pressureHpa: Double?,
    val waveHeightM: Double?,
    val wavePeriodSeconds: Double?,
    val sourceType: String,
    val sourceName: String?,
    val lastUpdated: Long,
    val conditionStatus: String,
    val statusExplanation: String?,
    val isPartialData: Boolean,
    val partialDataExplanation: String?,
    val coverageWarning: String? = null,
    val requestedLatitude: Double? = null,
    val requestedLongitude: Double? = null,
    val requestedArrivalTime: Long? = null,
    val requestedDepartureTime: Long? = null,
    val requestedRouteType: String? = null
)
