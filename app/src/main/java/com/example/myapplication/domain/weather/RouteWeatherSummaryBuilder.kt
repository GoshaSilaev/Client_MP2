package com.example.myapplication.domain.weather

import com.example.myapplication.model.WaypointForecastBundle

object RouteWeatherSummaryBuilder {

    fun fromBundles(bundles: List<WaypointForecastBundle>): RouteWeatherSummary {
        if (bundles.isEmpty()) {
            return RouteWeatherSummary(
                status = null,
                isStale = false,
                summaryText = "Прогноз пока не запрашивался"
            )
        }

        val aggregated = bundles.mapNotNull { bundle -> bundle.aggregatedForecast }
        val staleCount = bundles.count { bundle -> bundle.isStale }
        val emptyCount = bundles.count { bundle -> bundle.aggregatedForecast == null }

        val worstStatus = aggregated
            .map { forecast -> forecast.conditionStatus }
            .reduceOrNull(WeatherConditionEvaluator::maxSeverity)

        val summaryText = when {
            emptyCount == bundles.size && staleCount == 0 -> "Прогноз по точкам еще не получен"
            staleCount > 0 && emptyCount > 0 -> "Часть точек устарела, часть без прогноза"
            staleCount > 0 -> "Часть точек с устаревшим прогнозом"
            emptyCount > 0 -> "Часть точек без агрегированного прогноза"
            else -> "Прогноз доступен по всем точкам"
        }

        return RouteWeatherSummary(
            status = worstStatus,
            isStale = staleCount > 0,
            summaryText = summaryText
        )
    }
}
