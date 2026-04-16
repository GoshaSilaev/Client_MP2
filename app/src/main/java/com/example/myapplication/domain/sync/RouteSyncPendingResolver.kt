package com.example.myapplication.domain.sync

import com.example.myapplication.model.WaypointForecastBundle

object RouteSyncPendingResolver {

    fun isPendingSync(
        lastSyncTimestamp: Long?,
        routeUpdatedAt: Long,
        bundles: List<WaypointForecastBundle>
    ): Boolean {
        if (lastSyncTimestamp == null) return true
        return latestContentTimestamp(routeUpdatedAt, bundles) > lastSyncTimestamp
    }

    fun latestContentTimestamp(
        routeUpdatedAt: Long,
        bundles: List<WaypointForecastBundle>
    ): Long {
        val latestForecastTimestamp = buildList {
            bundles.forEach { bundle ->
                bundle.aggregatedForecast?.lastUpdated?.let(::add)
                bundle.sourceForecasts.mapTo(this) { forecast -> forecast.lastUpdated }
            }
        }.maxOrNull()

        return maxOf(
            routeUpdatedAt,
            latestForecastTimestamp ?: routeUpdatedAt
        )
    }
}
