package com.example.myapplication.navigation

object AppDestinations {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAP_HOME = "map_home"
    const val ACCOUNT = "account"
    const val OFFLINE_MAPS = "offline_maps"

    const val ROUTE_ID_ARG = "routeId"
    const val WAYPOINT_ID_ARG = "waypointId"
    const val FOCUS_WAYPOINT_ID_ARG = "focusWaypointId"
    const val MAP_HOME_SELECTED_ROUTE_RESULT = "mapHomeSelectedRoute"
    const val MAP_HOME_FOCUSED_WAYPOINT_RESULT = "mapHomeFocusedWaypoint"
    const val MAP_HOME_REFRESH_RESULT = "mapHomeRefresh"

    const val ROUTE_DETAILS = "route_details"
    const val ROUTE_DETAILS_PATTERN = "$ROUTE_DETAILS/{$ROUTE_ID_ARG}"

    const val ROUTE_EDIT = "route_edit"
    const val ROUTE_EDIT_PATTERN = "$ROUTE_EDIT/{$ROUTE_ID_ARG}?$FOCUS_WAYPOINT_ID_ARG={$FOCUS_WAYPOINT_ID_ARG}"

    const val ROUTE_FORECAST = "route_forecast"
    const val ROUTE_FORECAST_PATTERN = "$ROUTE_FORECAST/{$ROUTE_ID_ARG}"

    const val WEATHER_DETAILS = "weather_details"
    const val WEATHER_DETAILS_PATTERN = "$WEATHER_DETAILS/{$ROUTE_ID_ARG}/{$WAYPOINT_ID_ARG}"

    const val SETTINGS = "settings"

    fun routeDetails(routeId: String): String = "$ROUTE_DETAILS/$routeId"
    fun routeEdit(routeId: String, focusWaypointId: String? = null): String {
        return if (focusWaypointId.isNullOrBlank()) {
            "$ROUTE_EDIT/$routeId"
        } else {
            "$ROUTE_EDIT/$routeId?$FOCUS_WAYPOINT_ID_ARG=$focusWaypointId"
        }
    }
    fun routeForecast(routeId: String): String = "$ROUTE_FORECAST/$routeId"

    fun weatherDetails(routeId: String, waypointId: String): String =
        "$WEATHER_DETAILS/$routeId/$waypointId"
}
