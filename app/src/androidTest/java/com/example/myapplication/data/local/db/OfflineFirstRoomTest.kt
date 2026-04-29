package com.example.myapplication.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class OfflineFirstRoomTest {

    private lateinit var routeDao: RouteDao
    private lateinit var waypointDao: WaypointDao
    private lateinit var db: AppDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(
            context, AppDatabase::class.java
        ).build()
        routeDao = db.routeDao()
        waypointDao = db.waypointDao()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        db.close()
    }

    @Test
    @Throws(Exception::class)
    fun writeRouteAndReadInList() = runBlocking {
        val route = RouteEntity(
            id = "route1",
            userId = "user1",
            routeName = "Offline Route",
            geometry = emptyList(),
            totalDistance = 15.0,
            routeType = RouteType.HIKING.name,
            createdAt = 1000L,
            updatedAt = 1000L
        )
        routeDao.upsert(route)

        val routes = routeDao.getRoutesByUserId("user1")
        assertEquals(1, routes.size)
        assertEquals("Offline Route", routes[0].routeName)
    }

    @Test
    @Throws(Exception::class)
    fun cascadeDeleteRouteRemovesWaypoints() = runBlocking {
        val route = RouteEntity(
            id = "route1",
            userId = "user1",
            routeName = "Offline Route",
            geometry = emptyList(),
            totalDistance = 15.0,
            routeType = RouteType.HIKING.name,
            createdAt = 1000L,
            updatedAt = 1000L
        )
        routeDao.upsert(route)

        val waypoint = WaypointEntity(
            id = "wp1",
            routeId = "route1",
            latitude = 10.0,
            longitude = 20.0,
            pointName = "Camp",
            estimatedArrivalTime = null,
            orderIndex = 0
        )
        waypointDao.upsert(waypoint)

        // Check it exists
        var wps = waypointDao.getWaypointsByRouteId("route1")
        assertEquals(1, wps.size)

        // Delete route
        routeDao.deleteByUserIdAndRouteId("user1", "route1")

        // Check cascade
        wps = waypointDao.getWaypointsByRouteId("route1")
        assertEquals(0, wps.size)
    }
}
