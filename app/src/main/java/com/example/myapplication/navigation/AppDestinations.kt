package com.example.myapplication.navigation

object AppDestinations {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val ROUTES = "routes"

    const val ROUTE_DETAILS = "route_details"
    const val ROUTE_ID_ARG = "routeId"
    const val ROUTE_DETAILS_PATTERN = "$ROUTE_DETAILS/{$ROUTE_ID_ARG}"

    const val SETTINGS = "settings"

    fun routeDetails(routeId: String): String = "$ROUTE_DETAILS/$routeId"
}
