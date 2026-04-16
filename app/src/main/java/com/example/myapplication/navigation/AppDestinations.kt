package com.example.myapplication.navigation

object AppDestinations {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAP_HOME = "map_home"
    const val ROUTES = "routes"
    const val ACCOUNT_STUB = "account_stub"

    const val ROUTE_ID_ARG = "routeId"
    const val WAYPOINT_ID_ARG = "waypointId"
    const val NEW_WAYPOINT_ID = "new"
    const val MAP_HOME_SELECTED_ROUTE_RESULT = "mapHomeSelectedRoute"
    const val MAP_HOME_FOCUSED_WAYPOINT_RESULT = "mapHomeFocusedWaypoint"

    const val ROUTE_DETAILS = "route_details"
    const val ROUTE_DETAILS_PATTERN = "$ROUTE_DETAILS/{$ROUTE_ID_ARG}"

    const val ROUTE_EDIT = "route_edit"
    const val ROUTE_EDIT_PATTERN = "$ROUTE_EDIT/{$ROUTE_ID_ARG}"

    const val WAYPOINTS = "waypoints"
    const val WAYPOINTS_PATTERN = "$WAYPOINTS/{$ROUTE_ID_ARG}"

    const val WAYPOINT_EDIT = "waypoint_edit"
    const val WAYPOINT_EDIT_PATTERN = "$WAYPOINT_EDIT/{$ROUTE_ID_ARG}/{$WAYPOINT_ID_ARG}"

    const val ROUTE_FORECAST = "route_forecast"
    const val ROUTE_FORECAST_PATTERN = "$ROUTE_FORECAST/{$ROUTE_ID_ARG}"

    const val WEATHER_DETAILS = "weather_details"
    const val WEATHER_DETAILS_PATTERN = "$WEATHER_DETAILS/{$ROUTE_ID_ARG}/{$WAYPOINT_ID_ARG}"

    const val SETTINGS = "settings"

    fun routeDetails(routeId: String): String = "$ROUTE_DETAILS/$routeId"
    fun routeEdit(routeId: String): String = "$ROUTE_EDIT/$routeId"
    fun waypoints(routeId: String): String = "$WAYPOINTS/$routeId"
    fun routeForecast(routeId: String): String = "$ROUTE_FORECAST/$routeId"
    fun waypointEdit(routeId: String, waypointId: String): String =
        "$WAYPOINT_EDIT/$routeId/$waypointId"
    fun newWaypointEdit(routeId: String): String =
        waypointEdit(routeId = routeId, waypointId = NEW_WAYPOINT_ID)

    fun weatherDetails(routeId: String, waypointId: String): String =
        "$WEATHER_DETAILS/$routeId/$waypointId"
}
