package com.example.myapplication.data.remote

import com.example.myapplication.data.remote.dto.BackendWeatherForecastDto
import com.example.myapplication.data.remote.dto.CreateRouteRequestDto
import com.example.myapplication.data.remote.dto.ForecastByWaypointsRequestDto
import com.example.myapplication.data.remote.dto.ForecastWaypointRequestDto
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.UpdateRouteRequestDto
import com.example.myapplication.data.remote.dto.UserProfileResponseDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import com.example.myapplication.data.remote.dto.WaypointRequestDto
import com.example.myapplication.data.remote.dto.WaypointResponseDto
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import kotlin.math.roundToInt

fun UserProfileResponseDto.toDomain(lastSyncTimestamp: Long? = null): UserProfile {
    return UserProfile(
        id = id,
        email = email,
        lastSyncTimestamp = lastSyncTimestamp
    )
}

fun RouteResponseDto.toDomain(
    userId: String
): Route {
    return Route(
        id = id,
        userId = userId,
        routeName = routeName,
        geometry = BackendGeometryMapper.decode(geometry),
        totalDistance = totalDistance ?: 0.0,
        routeType = routeType.toRouteType(),
        createdAt = BackendTime.parseMillis(createdAt),
        updatedAt = BackendTime.parseMillis(updatedAt),
        remoteId = id,
        remoteUpdatedAt = BackendTime.parseMillis(updatedAt)
    )
}

fun WaypointResponseDto.toDomain(): Waypoint {
    return Waypoint(
        id = id,
        routeId = routeId,
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = BackendTime.parseMillis(estimatedArrivalTime),
        estimatedDepartureTime = estimatedDepartureTime?.let(BackendTime::parseMillis),
        orderIndex = orderIndex
    )
}

fun Route.toCreateRequestDto(
    waypoints: List<Waypoint>,
    now: Long = System.currentTimeMillis()
): CreateRouteRequestDto {
    return CreateRouteRequestDto(
        routeName = routeName,
        routeType = routeType.name,
        geometry = BackendGeometryMapper.encode(geometry),
        totalDistance = totalDistance,
        waypoints = waypoints.map { waypoint -> waypoint.toRequestDto(now) }
    )
}

fun Route.toUpdateRequestDto(
    waypoints: List<Waypoint>,
    now: Long = System.currentTimeMillis()
): UpdateRouteRequestDto {
    return UpdateRouteRequestDto(
        routeName = routeName,
        routeType = routeType.name,
        geometry = BackendGeometryMapper.encode(geometry),
        totalDistance = totalDistance,
        waypoints = waypoints.map { waypoint -> waypoint.toRequestDto(now) }
    )
}

fun Waypoint.toRequestDto(now: Long = System.currentTimeMillis()): WaypointRequestDto {
    return WaypointRequestDto(
        id = id,
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = BackendTime.formatMillis(estimatedArrivalTime ?: now),
        estimatedDepartureTime = estimatedDepartureTime?.let(BackendTime::formatMillis),
        orderIndex = orderIndex
    )
}

fun List<Waypoint>.toForecastRequestDto(
    routeType: RouteType,
    now: Long = System.currentTimeMillis()
): ForecastByWaypointsRequestDto {
    return ForecastByWaypointsRequestDto(
        routeType = routeType.name,
        waypoints = sortedBy { waypoint -> waypoint.orderIndex }
            .map { waypoint ->
                ForecastWaypointRequestDto(
                    clientWaypointId = waypoint.id,
                    latitude = waypoint.latitude,
                    longitude = waypoint.longitude,
                    pointName = waypoint.pointName,
                    estimatedArrivalTime = BackendTime.formatMillis(waypoint.estimatedArrivalTime ?: now),
                    estimatedDepartureTime = waypoint.estimatedDepartureTime?.let(BackendTime::formatMillis),
                    orderIndex = waypoint.orderIndex
                )
            }
    )
}

fun WaypointForecastResponseDto.toDomainBundle(routeType: RouteType? = null): WaypointForecastBundle {
    val waypointId = clientWaypointId
        ?: aggregatedForecast?.waypointId
        ?: forecastsBySource.firstOrNull()?.waypointId
        ?: pointName
    val requestSnapshot = ForecastRequestSnapshot(
        latitude = latitude,
        longitude = longitude,
        arrivalTime = BackendTime.parseMillis(estimatedArrivalTime),
        departureTime = estimatedDepartureTime?.let(BackendTime::parseMillis),
        routeType = routeType
    )

    val providerErrorMessage = providerErrors
        .takeIf { errors -> errors.isNotEmpty() }
        ?.joinToString(separator = "; ") { error -> "${error.sourceName}: ${error.message}" }

    return WaypointForecastBundle(
        waypointId = waypointId,
        sourceForecasts = forecastsBySource
            .map { forecast -> forecast.toDomainForecast(waypointId, requestSnapshot) }
            .sortedBy { forecast -> forecast.sourceName ?: forecast.id },
        aggregatedForecast = aggregatedForecast?.toDomainForecast(waypointId, requestSnapshot),
        message = providerErrorMessage
    )
}

private fun BackendWeatherForecastDto.toDomainForecast(
    localWaypointId: String,
    requestSnapshot: ForecastRequestSnapshot
): WeatherForecast {
    val missingFields = missingRequiredFields()
    val lowAccuracyMessage = if (lowTimeAccuracyFlag) {
        "Время прогноза подобрано с пониженной точностью."
    } else {
        null
    }
    val missingMessage = missingFields
        .takeIf { fields -> fields.isNotEmpty() }
        ?.joinToString(
            prefix = "Пока нет данных: ",
            separator = ", ",
            postfix = "."
        ) { field -> field.userLabel() }

    return WeatherForecast(
        id = id,
        waypointId = localWaypointId,
        forecastTime = BackendTime.parseMillis(forecastTime),
        forecastWindowStart = forecastWindowStart?.let(BackendTime::parseMillis),
        forecastWindowEnd = forecastWindowEnd?.let(BackendTime::parseMillis),
        worstForecastTime = worstForecastTime?.let(BackendTime::parseMillis),
        temperatureC = temperatureC,
        temperatureMinC = temperatureMinC,
        temperatureMaxC = temperatureMaxC,
        windSpeedMs = windSpeedMs,
        windSpeedMinMs = windSpeedMinMs,
        windSpeedMaxMs = windSpeedMaxMs,
        windDirectionDeg = windDirectionDeg?.roundToInt(),
        precipitationProbabilityPct = precipitationProbabilityPct,
        precipitationProbabilityMaxPct = precipitationProbabilityMaxPct,
        precipitationIntensityMmH = precipitationIntensityMmH,
        precipitationIntensityMaxMmH = precipitationIntensityMaxMmH,
        pressureHpa = pressureHpa,
        waveHeightM = waveHeightMaxM ?: waveHeightM,
        wavePeriodSeconds = wavePeriodMaxSeconds ?: wavePeriodSeconds,
        sourceType = sourceType,
        sourceName = sourceName,
        lastUpdated = BackendTime.parseMillis(lastUpdated),
        conditionStatus = status.toWeatherConditionStatus(),
        statusExplanation = null,
        isPartialData = missingFields.isNotEmpty() || lowTimeAccuracyFlag || !coverageWarning.isNullOrBlank(),
        partialDataExplanation = listOfNotNull(missingMessage, coverageWarning, lowAccuracyMessage)
            .joinToString(separator = " ")
            .takeIf { message -> message.isNotBlank() },
        coverageWarning = coverageWarning,
        requestedLatitude = requestSnapshot.latitude,
        requestedLongitude = requestSnapshot.longitude,
        requestedArrivalTime = requestSnapshot.arrivalTime,
        requestedDepartureTime = requestSnapshot.departureTime,
        requestedRouteType = requestSnapshot.routeType
    )
}

private data class ForecastRequestSnapshot(
    val latitude: Double,
    val longitude: Double,
    val arrivalTime: Long,
    val departureTime: Long?,
    val routeType: RouteType?
)

fun String?.toRouteType(): RouteType {
    return when (this?.uppercase()) {
        "WATER" -> RouteType.WATER
        else -> RouteType.HIKING
    }
}

private fun BackendWeatherForecastDto.missingRequiredFields(): List<String> {
    return buildList {
        if (temperatureC == null) add("temperatureC")
        if (windSpeedMs == null) add("windSpeedMs")
        if (windDirectionDeg == null) add("windDirectionDeg")
        if (precipitationProbabilityPct == null) add("precipitationProbabilityPct")
        if (pressureHpa == null) add("pressureHpa")
        if (status == null) add("status")
    }
}

private fun String.userLabel(): String {
    return when (this) {
        "temperatureC" -> "температура"
        "windSpeedMs" -> "ветер"
        "windDirectionDeg" -> "направление ветра"
        "precipitationProbabilityPct" -> "вероятность осадков"
        "pressureHpa" -> "давление"
        "status" -> "статус"
        else -> this
    }
}

private fun String?.toWeatherConditionStatus(): WeatherConditionStatus {
    return when (this?.uppercase()) {
        "ATTENTION", "WARNING", "CAUTION" -> WeatherConditionStatus.ATTENTION
        "DANGEROUS", "DANGER" -> WeatherConditionStatus.DANGEROUS
        else -> WeatherConditionStatus.FAVORABLE
    }
}
