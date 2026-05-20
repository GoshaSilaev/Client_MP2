package com.example.myapplication.feature.weather.route

import com.example.myapplication.feature.weather.common.ForecastEditNotice
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherForecast

data class RouteForecastItem(
    val waypointId: String,
    val pointName: String,
    val estimatedArrivalTime: Long?,
    val estimatedDepartureTime: Long?,
    val sourceCount: Int,
    val aggregatedForecast: WeatherForecast?,
    val statusExplanation: String? = null,
    val hasPartialData: Boolean = false,
    val partialDataMessage: String? = null,
    val isStale: Boolean = false,
    val message: String? = null,
    val forecastEditNotice: ForecastEditNotice? = null
)

sealed interface RouteForecastUiState {
    data object Loading : RouteForecastUiState
    data class Error(val message: String) : RouteForecastUiState
    data class Empty(
        val routeId: String,
        val routeName: String
    ) : RouteForecastUiState

    data class Content(
        val routeId: String,
        val routeName: String,
        val routeType: RouteType,
        val routeUpdatedAt: Long,
        val items: List<RouteForecastItem>,
        val forecastEditSummary: String? = null,
        val isRefreshing: Boolean = false,
        val needsMapHomeRefresh: Boolean = false,
        val infoMessage: String? = null,
        val errorMessage: String? = null
    ) : RouteForecastUiState
}
