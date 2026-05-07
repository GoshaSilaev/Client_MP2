package com.example.myapplication.feature.weather.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
import com.example.myapplication.domain.weather.hasPartialData
import com.example.myapplication.domain.weather.partialDataExplanation
import com.example.myapplication.domain.weather.WeatherStatusExplainer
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
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository,
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository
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
        return WeatherDetailsData(
            waypointName = waypoint.pointName,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            routeType = currentUserId?.let { userId ->
                routesRepository.getRouteById(userId, routeId)?.routeType
            },
            bundle = forecastBundle,
            useImperialUnits = settingsRepository.getSettings().useImperialUnits
        )
    }

    private fun WeatherDetailsData.toUiState(
        refreshMessage: String? = null,
        needsMapHomeRefresh: Boolean = false
    ): WeatherDetailsUiState {
        val isEmpty = bundle == null ||
            (bundle.aggregatedForecast == null && bundle.sourceForecasts.isEmpty())
        if (isEmpty) {
            return WeatherDetailsUiState.Empty(waypointName = waypointName)
        }

        val statusSource = resolveStatusSource(bundle)
        return WeatherDetailsUiState.Content(
            waypointName = waypointName,
            latitude = latitude,
            longitude = longitude,
            routeType = routeType,
            aggregatedForecast = bundle?.aggregatedForecast,
            sourceForecasts = bundle?.sourceForecasts.orEmpty(),
            statusExplanation = statusSource?.statusExplanation
                ?: statusSource?.let { WeatherStatusExplainer.explain(it) }
                ?: "Недостаточно данных для объяснения статуса",
            hasPartialData = bundle?.hasPartialData() == true,
            partialDataMessage = bundle?.partialDataExplanation(),
            isMockData = statusSource?.isMockForecast() == true,
            useImperialUnits = useImperialUnits,
            isStale = bundle?.isStale == true,
            message = bundle?.message,
            refreshMessage = refreshMessage,
            needsMapHomeRefresh = needsMapHomeRefresh
        )
    }

    private data class WeatherDetailsData(
        val waypointName: String,
        val latitude: Double,
        val longitude: Double,
        val routeType: com.example.myapplication.model.RouteType?,
        val bundle: WaypointForecastBundle?,
        val useImperialUnits: Boolean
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

    private fun WeatherForecast.isMockForecast(): Boolean {
        return sourceName?.contains("Mock", ignoreCase = true) == true ||
            sourceName?.contains("Демо", ignoreCase = true) == true ||
            statusExplanation?.contains("Mock", ignoreCase = true) == true ||
            statusExplanation?.contains("Демо", ignoreCase = true) == true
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
