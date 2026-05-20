package com.example.myapplication.domain.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSyncPendingResolverTest {

    @Test
    fun `marks route dirty when route is newer than last sync`() {
        assertTrue(
            RouteSyncPendingResolver.isPendingSync(
                lastSyncTimestamp = 100L,
                routeUpdatedAt = 150L
            )
        )
    }

    @Test
    fun `keeps route clean when route is older than last sync`() {
        assertFalse(
            RouteSyncPendingResolver.isPendingSync(
                lastSyncTimestamp = 200L,
                routeUpdatedAt = 150L
            )
        )
    }

    @Test
    fun `marks route dirty when route has never synced`() {
        assertTrue(
            RouteSyncPendingResolver.isPendingSync(
                lastSyncTimestamp = null,
                routeUpdatedAt = 150L
            )
        )
    }
}
