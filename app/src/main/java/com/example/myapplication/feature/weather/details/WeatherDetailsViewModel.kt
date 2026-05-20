package com.example.myapplication.feature.weather.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
import com.example.myapplication.domain.weather.hasPartialData
import com.example.myapplication.domain.weather.partialDataExplanation
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.feature.weather.common.forecastEditNotice
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherDetailsViewModel(
    private val routeId: String,
    private val waypointId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val getWaypointForecastBundle: GetWaypointForecastBundleUseCase = AppContainer.getWaypointForecastBundleUseCase,
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<WeatherDetailsUiState>(WeatherDetailsUiState.Loading)
    val uiState: StateFlow<WeatherDetailsUiState> = _uiState.asStateFlow()

    init {
        loadForecast()
    }

    fun loadForecast() {
        viewModelScope.launch {
            _uiState.value = WeatherDetailsUiState.Loading

            runCatching { loadData() }.onSuccess { data ->
                _uiState.value = data.toUiState()
            }.onFailure { error ->
                _uiState.value = WeatherDetailsUiState.Error(
                    error.toUserMessage("Не удалось загрузить прогноз")
                )
            }
        }
    }

    fun refreshForecast() {
        val current = _uiState.value
        if (current is WeatherDetailsUiState.Content && current.isRefreshing) return

        viewModelScope.launch {
            if (current is WeatherDetailsUiState.Content) {
                _uiState.value = current.copy(isRefreshing = true, refreshMessage = null)
            } else {
                _uiState.value = WeatherDetailsUiState.Loading
            }

            runCatching {
                weatherRepository.refreshForecastByWaypointId(routeId, waypointId)
                loadData()
            }.onSuccess { data ->
                _uiState.value = data.toUiState(
                    refreshMessage = "Прогноз обновлен",
                    needsMapHomeRefresh = true
                )
            }.onFailure { error ->
                val message = error.toUserMessage("Не удалось обновить прогноз")
                _uiState.value = if (current is WeatherDetailsUiState.Content) {
                    current.copy(isRefreshing = false, refreshMessage = message)
                } else {
                    WeatherDetailsUiState.Error(message)
                }
            }
        }
    }

    private suspend fun loadData(): WeatherDetailsData {
        val currentUserId = authRepository.currentUser.value?.id
        val waypoint = waypointsRepository.getWaypointById(routeId, waypointId)
            ?: throw IllegalStateException("Остановка не найдена")
        val forecastBundle = getWaypointForecastBundle(waypointId)
        val route = currentUserId?.let { userId ->
            routesRepository.getRouteById(userId, routeId)
        }
        return WeatherDetailsData(
            waypoint = waypoint,
            routeType = route?.routeType,
            routeUpdatedAt = route?.updatedAt,
            bundle = forecastBundle
        )
    }

    private fun WeatherDetailsData.toUiState(
        refreshMessage: String? = null,
        needsMapHomeRefresh: Boolean = false
    ): WeatherDetailsUiState {
        val forecastBundle = bundle
        if (
            forecastBundle == null ||
            (forecastBundle.aggregatedForecast == null && forecastBundle.sourceForecasts.isEmpty())
        ) {
            return WeatherDetailsUiState.Empty(waypointName = waypoint.pointName)
        }

        val statusSource = resolveStatusSource(forecastBundle)
        val editNotice = forecastEditNotice(
            routeUpdatedAt = routeUpdatedAt,
            waypoint = waypoint,
            bundle = forecastBundle
        )
        return WeatherDetailsUiState.Content(
            waypointName = waypoint.pointName,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            routeType = routeType,
            aggregatedForecast = forecastBundle.aggregatedForecast,
            sourceForecasts = forecastBundle.sourceForecasts,
            statusExplanation = statusSource?.statusExplanation
                ?: statusSource?.let { WeatherStatusExplainer.explain(it) }
                ?: "Недостаточно данных для объяснения статуса",
            hasPartialData = forecastBundle.hasPartialData(),
            partialDataMessage = forecastBundle.partialDataExplanation(),
            isStale = forecastBundle.isStale,
            message = forecastBundle.message,
            forecastEditMessage = editNotice?.detailMessage,
            isForecastOutdated = editNotice != null,
            refreshMessage = refreshMessage,
            needsMapHomeRefresh = needsMapHomeRefresh
        )
    }

    private data class WeatherDetailsData(
        val waypoint: Waypoint,
        val routeType: RouteType?,
        val routeUpdatedAt: Long?,
        val bundle: WaypointForecastBundle?
    )

    private fun resolveStatusSource(bundle: WaypointForecastBundle?): WeatherForecast? {
        if (bundle == null) return null
        val aggregated = bundle.aggregatedForecast
        if (aggregated != null) return aggregated
        return bundle.sourceForecasts
            .maxByOrNull { forecast ->
                when (forecast.conditionStatus) {
                    WeatherConditionStatus.FAVORABLE -> 0
                    WeatherConditionStatus.ATTENTION -> 1
                    WeatherConditionStatus.DANGEROUS -> 2
                }
            }
    }

    companion object {
        fun factory(routeId: String, waypointId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WeatherDetailsViewModel(routeId, waypointId) as T
                }
            }
        }
    }
}
