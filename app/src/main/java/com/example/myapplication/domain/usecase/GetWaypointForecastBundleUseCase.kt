package com.example.myapplication.domain.usecase

import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.model.WaypointForecastBundle

class GetWaypointForecastBundleUseCase(
    private val weatherRepository: WeatherRepository
) {
    suspend operator fun invoke(waypointId: String): WaypointForecastBundle? {
        return weatherRepository.getForecastBundleByWaypointId(waypointId)
    }
}
