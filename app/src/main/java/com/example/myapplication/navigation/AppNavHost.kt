package com.example.myapplication.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.myapplication.feature.auth.login.LoginScreen
import com.example.myapplication.feature.auth.login.LoginViewModel
import com.example.myapplication.feature.auth.register.RegisterScreen
import com.example.myapplication.feature.auth.register.RegisterViewModel
import com.example.myapplication.feature.route.details.RouteDetailsScreen
import com.example.myapplication.feature.route.details.RouteDetailsViewModel
import com.example.myapplication.feature.routes.RoutesListScreen
import com.example.myapplication.feature.routes.RoutesListViewModel
import com.example.myapplication.feature.settings.SettingsScreen
import com.example.myapplication.feature.settings.SettingsViewModel
import com.example.myapplication.feature.splash.SplashScreen
import com.example.myapplication.feature.splash.SplashViewModel
import com.example.myapplication.feature.waypoints.edit.WaypointEditScreen
import com.example.myapplication.feature.waypoints.edit.WaypointEditViewModel
import com.example.myapplication.feature.waypoints.list.WaypointsListScreen
import com.example.myapplication.feature.waypoints.list.WaypointsListViewModel
import com.example.myapplication.feature.weather.details.WeatherDetailsScreen
import com.example.myapplication.feature.weather.details.WeatherDetailsViewModel

@Composable
fun RoutePlannerApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = AppDestinations.SPLASH
    ) {
        composable(AppDestinations.SPLASH) {
            val viewModel: SplashViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SplashScreen(
                uiState = uiState,
                onRetry = viewModel::checkSession,
                onNavigateToLogin = {
                    navController.navigate(AppDestinations.LOGIN) {
                        popUpTo(AppDestinations.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToRoutes = {
                    navController.navigate(AppDestinations.ROUTES) {
                        popUpTo(AppDestinations.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.LOGIN) {
            val viewModel: LoginViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LoginScreen(
                uiState = uiState,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onLoginClick = viewModel::login,
                onNavigateToRegister = {
                    navController.navigate(AppDestinations.REGISTER)
                },
                onLoginSuccess = {
                    viewModel.onNavigationHandled()
                    navController.navigate(AppDestinations.ROUTES) {
                        popUpTo(AppDestinations.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.REGISTER) {
            val viewModel: RegisterViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            RegisterScreen(
                uiState = uiState,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onRegisterClick = viewModel::register,
                onBackToLogin = { navController.popBackStack() },
                onRegistrationSuccess = {
                    viewModel.onNavigationHandled()
                    navController.navigate(AppDestinations.ROUTES) {
                        popUpTo(AppDestinations.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.ROUTES) {
            val viewModel: RoutesListViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OnResumeEffect(onResume = viewModel::loadRoutes)

            RoutesListScreen(
                uiState = uiState,
                onCreateRoute = viewModel::createRoute,
                onDeleteRoute = viewModel::deleteRoute,
                onOpenRoute = { routeId ->
                    navController.navigate(AppDestinations.routeDetails(routeId))
                },
                onRetry = viewModel::loadRoutes,
                onOpenSettings = {
                    navController.navigate(AppDestinations.SETTINGS)
                }
            )
        }

        composable(
            route = AppDestinations.ROUTE_DETAILS_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val viewModel: RouteDetailsViewModel = viewModel(
                factory = RouteDetailsViewModel.factory(routeId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OnResumeEffect(onResume = viewModel::loadRoute)

            RouteDetailsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onOpenWaypoints = { currentRouteId ->
                    navController.navigate(AppDestinations.waypoints(currentRouteId))
                },
                onRequestForecast = viewModel::requestForecastMock,
                onRetry = viewModel::loadRoute
            )
        }

        composable(
            route = AppDestinations.WAYPOINTS_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val viewModel: WaypointsListViewModel = viewModel(
                factory = WaypointsListViewModel.factory(routeId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OnResumeEffect(onResume = viewModel::loadWaypoints)

            WaypointsListScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onAddWaypoint = viewModel::addWaypoint,
                onDeleteWaypoint = viewModel::deleteWaypoint,
                onEditWaypoint = { waypointId ->
                    navController.navigate(AppDestinations.waypointEdit(routeId, waypointId))
                },
                onOpenWeather = { waypointId ->
                    navController.navigate(AppDestinations.weatherDetails(routeId, waypointId))
                },
                onRetry = viewModel::loadWaypoints
            )
        }

        composable(
            route = AppDestinations.WAYPOINT_EDIT_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                },
                navArgument(AppDestinations.WAYPOINT_ID_ARG) {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val waypointId = backStackEntry.arguments
                ?.getString(AppDestinations.WAYPOINT_ID_ARG)
                .orEmpty()

            val viewModel: WaypointEditViewModel = viewModel(
                factory = WaypointEditViewModel.factory(routeId, waypointId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            WaypointEditScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onPointNameChange = viewModel::onPointNameChange,
                onEstimatedArrivalChange = viewModel::onEstimatedArrivalChange,
                onLatitudeChange = viewModel::onLatitudeChange,
                onLongitudeChange = viewModel::onLongitudeChange,
                onSave = viewModel::save,
                onSaved = {
                    viewModel.onSavedHandled()
                    navController.popBackStack()
                },
                onRetry = viewModel::loadWaypoint
            )
        }

        composable(
            route = AppDestinations.WEATHER_DETAILS_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                },
                navArgument(AppDestinations.WAYPOINT_ID_ARG) {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val waypointId = backStackEntry.arguments
                ?.getString(AppDestinations.WAYPOINT_ID_ARG)
                .orEmpty()

            val viewModel: WeatherDetailsViewModel = viewModel(
                factory = WeatherDetailsViewModel.factory(routeId, waypointId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            WeatherDetailsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onRetry = viewModel::loadForecast
            )
        }

        composable(AppDestinations.SETTINGS) {
            val viewModel: SettingsViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onLogout = viewModel::logout,
                onLogoutSuccess = {
                    viewModel.onLogoutHandled()
                    navController.navigate(AppDestinations.LOGIN) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

@Composable
private fun OnResumeEffect(
    onResume: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
