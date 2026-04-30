package com.example.myapplication.domain.usecase

import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.weather.RouteWeatherSummary
import com.example.myapplication.domain.weather.RouteWeatherSummaryBuilder
import com.example.myapplication.model.WaypointForecastBundle

class GetRouteWeatherSummaryUseCase(
    private val weatherRepository: WeatherRepository
) {

    suspend operator fun invoke(
        routeId: String,
        waypointCount: Int
    ): RouteWeatherSnapshot {
        if (waypointCount == 0) {
            return RouteWeatherSnapshot(
                summary = RouteWeatherSummary(
                    status = null,
                    isStale = false,
                    summaryText = "Нет ключевых точек"
                ),
                bundles = emptyList()
            )
        }

        return runCatching {
            val bundles = weatherRepository.getForecastBundlesByRouteId(routeId)
            RouteWeatherSnapshot(
                summary = RouteWeatherSummaryBuilder.fromBundles(bundles),
                bundles = bundles
            )
        }.getOrElse { error ->
            RouteWeatherSnapshot(
                summary = RouteWeatherSummary(
                    status = null,
                    isStale = true,
                    summaryText = error.message ?: "Не удалось загрузить сводку прогноза"
                ),
                bundles = emptyList()
            )
        }
    }
}

data class RouteWeatherSnapshot(
    val summary: RouteWeatherSummary,
    val bundles: List<WaypointForecastBundle>
)
