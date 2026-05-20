package com.example.myapplication.domain.sync

object RouteSyncPendingResolver {

    fun isPendingSync(
        lastSyncTimestamp: Long?,
        routeUpdatedAt: Long
    ): Boolean {
        if (lastSyncTimestamp == null) return true
        return routeUpdatedAt > lastSyncTimestamp
    }
}
