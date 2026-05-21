package com.example.myapplication.data.local.db.mapper

import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.UserProfileEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast

fun UserProfileEntity.toDomain(): UserProfile {
    return UserProfile(
        id = id,
        email = email,
        lastSyncTimestamp = lastSyncTimestamp
    )
}

fun UserProfile.toEntity(): UserProfileEntity {
    return UserProfileEntity(
        id = id,
        email = email,
        lastSyncTimestamp = lastSyncTimestamp
    )
}

fun RouteEntity.toDomain(): Route {
    return Route(
        id = id,
        userId = userId,
        routeName = routeName,
        geometry = geometry,
        totalDistance = totalDistance,
        routeType = runCatching { RouteType.valueOf(routeType) }.getOrDefault(RouteType.HIKING),
        createdAt = createdAt,
        updatedAt = updatedAt,
        remoteId = remoteId,
        remoteUpdatedAt = remoteUpdatedAt,
        syncClientId = syncClientId
    )
}

fun Route.toEntity(): RouteEntity {
    return RouteEntity(
        id = id,
        userId = userId,
        routeName = routeName,
        geometry = geometry,
        totalDistance = totalDistance,
        routeType = routeType.name,
        createdAt = createdAt,
        updatedAt = updatedAt,
        remoteId = remoteId,
        remoteUpdatedAt = remoteUpdatedAt,
        syncClientId = syncClientId
    )
}

fun WaypointEntity.toDomain(): Waypoint {
    return Waypoint(
        id = id,
        routeId = routeId,
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = estimatedArrivalTime,
        estimatedDepartureTime = estimatedDepartureTime,
        orderIndex = orderIndex
    )
}

fun Waypoint.toEntity(): WaypointEntity {
    return WaypointEntity(
        id = id,
        routeId = routeId,
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = estimatedArrivalTime,
        estimatedDepartureTime = estimatedDepartureTime,
        orderIndex = orderIndex
    )
}

fun WeatherForecastEntity.toDomain(): WeatherForecast {
    return WeatherForecast(
        id = id,
        waypointId = waypointId,
        forecastTime = forecastTime,
        forecastWindowStart = forecastWindowStart,
        forecastWindowEnd = forecastWindowEnd,
        worstForecastTime = worstForecastTime,
        temperatureC = temperatureC,
        temperatureMinC = temperatureMinC,
        temperatureMaxC = temperatureMaxC,
        windSpeedMs = windSpeedMs,
        windSpeedMinMs = windSpeedMinMs,
        windSpeedMaxMs = windSpeedMaxMs,
        windDirectionDeg = windDirectionDeg,
        precipitationProbabilityPct = precipitationProbabilityPct,
        precipitationProbabilityMaxPct = precipitationProbabilityMaxPct,
        precipitationIntensityMmH = precipitationIntensityMmH,
        precipitationIntensityMaxMmH = precipitationIntensityMaxMmH,
        pressureHpa = pressureHpa,
        waveHeightM = waveHeightM,
        wavePeriodSeconds = wavePeriodSeconds,
        sourceType = sourceType,
        sourceName = sourceName,
        lastUpdated = lastUpdated,
        conditionStatus = runCatching { WeatherConditionStatus.valueOf(conditionStatus) }
            .getOrDefault(WeatherConditionStatus.FAVORABLE),
        statusExplanation = statusExplanation,
        isPartialData = isPartialData,
        partialDataExplanation = partialDataExplanation,
        coverageWarning = coverageWarning,
        requestedLatitude = requestedLatitude,
        requestedLongitude = requestedLongitude,
        requestedArrivalTime = requestedArrivalTime,
        requestedDepartureTime = requestedDepartureTime,
        requestedRouteType = requestedRouteType?.let { value ->
            runCatching { RouteType.valueOf(value) }.getOrNull()
        }
    )
}

fun WeatherForecast.toEntity(): WeatherForecastEntity {
    return WeatherForecastEntity(
        id = id,
        waypointId = waypointId,
        forecastTime = forecastTime,
        forecastWindowStart = forecastWindowStart,
        forecastWindowEnd = forecastWindowEnd,
        worstForecastTime = worstForecastTime,
        temperatureC = temperatureC,
        temperatureMinC = temperatureMinC,
        temperatureMaxC = temperatureMaxC,
        windSpeedMs = windSpeedMs,
        windSpeedMinMs = windSpeedMinMs,
        windSpeedMaxMs = windSpeedMaxMs,
        windDirectionDeg = windDirectionDeg,
        precipitationProbabilityPct = precipitationProbabilityPct,
        precipitationProbabilityMaxPct = precipitationProbabilityMaxPct,
        precipitationIntensityMmH = precipitationIntensityMmH,
        precipitationIntensityMaxMmH = precipitationIntensityMaxMmH,
        pressureHpa = pressureHpa,
        waveHeightM = waveHeightM,
        wavePeriodSeconds = wavePeriodSeconds,
        sourceType = sourceType,
        sourceName = sourceName,
        lastUpdated = lastUpdated,
        conditionStatus = conditionStatus.name,
        statusExplanation = statusExplanation,
        isPartialData = isPartialData,
        partialDataExplanation = partialDataExplanation,
        coverageWarning = coverageWarning,
        requestedLatitude = requestedLatitude,
        requestedLongitude = requestedLongitude,
        requestedArrivalTime = requestedArrivalTime,
        requestedDepartureTime = requestedDepartureTime,
        requestedRouteType = requestedRouteType?.name
    )
}
