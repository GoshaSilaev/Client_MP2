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
        var latestTimestamp = routeUpdatedAt
        bundles.forEach { bundle ->
            bundle.aggregatedForecast?.lastUpdated?.let { timestamp ->
                latestTimestamp = maxOf(latestTimestamp, timestamp)
            }
            bundle.sourceForecasts.forEach { forecast ->
                latestTimestamp = maxOf(latestTimestamp, forecast.lastUpdated)
            }
        }
        return latestTimestamp
    }
}
