package com.example.myapplication.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class MockSyncPlanResolverTest {

    @Test
    fun `returns upload when remote snapshot missing`() {
        val action = MockSyncPlanResolver.resolve(
            local = summary(routeCount = 2, waypointCount = 4, latest = 20L),
            remote = null
        )

        assertEquals(SyncAction.UPLOAD, action)
    }

    @Test
    fun `returns download when remote snapshot newer`() {
        val action = MockSyncPlanResolver.resolve(
            local = summary(routeCount = 1, waypointCount = 2, latest = 20L),
            remote = summary(routeCount = 1, waypointCount = 2, latest = 30L)
        )

        assertEquals(SyncAction.DOWNLOAD, action)
    }

    @Test
    fun `returns no changes when summaries equal`() {
        val action = MockSyncPlanResolver.resolve(
            local = summary(routeCount = 1, waypointCount = 2, latest = 30L),
            remote = summary(routeCount = 1, waypointCount = 2, latest = 30L)
        )

        assertEquals(SyncAction.NO_CHANGES, action)
    }

    @Test
    fun `returns upload when forecast count is higher locally with same timestamps`() {
        val action = MockSyncPlanResolver.resolve(
            local = summary(routeCount = 1, waypointCount = 2, forecastCount = 3, latest = 30L),
            remote = summary(routeCount = 1, waypointCount = 2, forecastCount = 1, latest = 30L)
        )

        assertEquals(SyncAction.UPLOAD, action)
    }

    private fun summary(
        routeCount: Int,
        waypointCount: Int,
        forecastCount: Int = 0,
        latest: Long?
    ): SyncSnapshotSummary {
        return SyncSnapshotSummary(
            routeCount = routeCount,
            waypointCount = waypointCount,
            forecastCount = forecastCount,
            latestContentTimestamp = latest
        )
    }
}
