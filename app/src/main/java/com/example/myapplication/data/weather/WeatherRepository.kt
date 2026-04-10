package com.example.myapplication.data.weather

import com.example.myapplication.model.WeatherForecast

interface WeatherRepository {
    suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast?
}
