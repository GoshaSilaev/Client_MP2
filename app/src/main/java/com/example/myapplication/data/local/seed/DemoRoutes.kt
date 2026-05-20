package com.example.myapplication.data.local.seed

object DemoRoutes {
    const val ROUTE_1 = "route-1"
    const val ROUTE_2 = "route-2"
    const val ROUTE_3 = "route-3"

    val routeIds = setOf(ROUTE_1, ROUTE_2, ROUTE_3)
    val routeNames = setOf("Карельский трек", "Ладожский берег", "Тест прогноза")

    fun isDemoRouteId(routeId: String): Boolean = routeId in routeIds

    fun isLikelyDemoRoute(routeId: String, routeName: String): Boolean {
        return routeId in routeIds || routeName in routeNames
    }
}
