package com.example.myapplication.core.di

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.FakeAuthRepository
import com.example.myapplication.data.routes.FakeRoutesRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.FakeWaypointsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.FakeWeatherRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
import com.example.myapplication.domain.usecase.RefreshRouteForecastUseCase

object AppContainer {
    val authRepository: AuthRepository by lazy { FakeAuthRepository() }
    val routesRepository: RoutesRepository by lazy { FakeRoutesRepository() }
    val waypointsRepository: WaypointsRepository by lazy { FakeWaypointsRepository() }
    val weatherRepository: WeatherRepository by lazy {
        FakeWeatherRepository(waypointsRepository = waypointsRepository)
    }

    val getRoutesWithWaypointCountUseCase: GetRoutesWithWaypointCountUseCase by lazy {
        GetRoutesWithWaypointCountUseCase(
            routesRepository = routesRepository,
            waypointsRepository = waypointsRepository
        )
    }

    val refreshRouteForecastUseCase: RefreshRouteForecastUseCase by lazy {
        RefreshRouteForecastUseCase(weatherRepository = weatherRepository)
    }

    val getWaypointForecastBundleUseCase: GetWaypointForecastBundleUseCase by lazy {
        GetWaypointForecastBundleUseCase(weatherRepository = weatherRepository)
    }
}
