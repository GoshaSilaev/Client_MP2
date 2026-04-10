package com.example.myapplication.domain.usecase

import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.model.WaypointForecastBundle

class RefreshRouteForecastUseCase(
    private val weatherRepository: WeatherRepository
) {
    suspend operator fun invoke(routeId: String): List<WaypointForecastBundle> {
        return weatherRepository.refreshForecastByRouteId(routeId)
    }
}
