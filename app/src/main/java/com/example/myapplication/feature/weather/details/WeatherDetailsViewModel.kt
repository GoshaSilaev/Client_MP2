package com.example.myapplication.feature.weather.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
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
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val getWaypointForecastBundle: GetWaypointForecastBundleUseCase = AppContainer.getWaypointForecastBundleUseCase,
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

            runCatching {
                val waypoint = waypointsRepository.getWaypointById(routeId, waypointId)
                    ?: throw IllegalStateException("Точка не найдена")
                val forecastBundle = getWaypointForecastBundle(waypointId)
                Triple(
                    waypoint.pointName,
                    forecastBundle,
                    settingsRepository.getSettings().useImperialUnits
                )
            }.onSuccess { (waypointName, bundle, useImperialUnits) ->
                val isEmpty = bundle == null ||
                    (bundle.aggregatedForecast == null && bundle.sourceForecasts.isEmpty())
                _uiState.value = if (isEmpty) {
                    WeatherDetailsUiState.Empty(waypointName = waypointName)
                } else {
                    val statusSource = resolveStatusSource(bundle)
                    WeatherDetailsUiState.Content(
                        waypointName = waypointName,
                        aggregatedForecast = bundle?.aggregatedForecast,
                        sourceForecasts = bundle?.sourceForecasts.orEmpty(),
                        statusExplanation = statusSource?.statusExplanation
                            ?: statusSource?.let { WeatherStatusExplainer.explain(it) }
                            ?: "Недостаточно данных для объяснения статуса",
                        hasPartialData = bundle?.hasPartialData() == true,
                        isMockData = true,
                        useImperialUnits = useImperialUnits,
                        isStale = bundle?.isStale == true,
                        message = bundle?.message
                    )
                }
            }.onFailure { error ->
                _uiState.value = WeatherDetailsUiState.Error(
                    error.message ?: "Не удалось загрузить прогноз"
                )
            }
        }
    }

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

    private fun WaypointForecastBundle.hasPartialData(): Boolean {
        return listOfNotNull(aggregatedForecast)
            .plus(sourceForecasts)
            .any { forecast ->
                forecast.precipitationIntensityMmH == null ||
                    (forecast.waveHeightM == null) != (forecast.wavePeriodSeconds == null)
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
