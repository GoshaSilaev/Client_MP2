package com.example.myapplication.core.di

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.FakeAuthRepository
import com.example.myapplication.data.routes.FakeRoutesRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.FakeWaypointsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.FakeWeatherRepository
import com.example.myapplication.data.weather.WeatherRepository

object AppContainer {
    val authRepository: AuthRepository by lazy { FakeAuthRepository() }
    val routesRepository: RoutesRepository by lazy { FakeRoutesRepository() }
    val waypointsRepository: WaypointsRepository by lazy { FakeWaypointsRepository() }
    val weatherRepository: WeatherRepository by lazy { FakeWeatherRepository() }
}
