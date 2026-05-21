package com.example.myapplication.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.myapplication.feature.account.AccountScreen
import com.example.myapplication.feature.account.AccountViewModel
import com.example.myapplication.feature.auth.login.LoginScreen
import com.example.myapplication.feature.auth.login.LoginViewModel
import com.example.myapplication.feature.auth.register.RegisterScreen
import com.example.myapplication.feature.auth.register.RegisterViewModel
import com.example.myapplication.feature.map.home.MapHomeScreen
import com.example.myapplication.feature.map.home.MapHomeViewModel
import com.example.myapplication.feature.map.offline.OfflineMapDownloadScreen
import com.example.myapplication.feature.route.details.RouteDetailsScreen
import com.example.myapplication.feature.route.details.RouteDetailsUiState
import com.example.myapplication.feature.route.details.RouteDetailsViewModel
import com.example.myapplication.feature.route.edit.RouteEditScreen
import com.example.myapplication.feature.route.edit.RouteEditViewModel
import com.example.myapplication.feature.settings.SettingsScreen
import com.example.myapplication.feature.settings.SettingsViewModel
import com.example.myapplication.feature.splash.SplashScreen
import com.example.myapplication.feature.splash.SplashViewModel
import com.example.myapplication.feature.weather.details.WeatherDetailsScreen
import com.example.myapplication.feature.weather.details.WeatherDetailsUiState
import com.example.myapplication.feature.weather.details.WeatherDetailsViewModel
import com.example.myapplication.feature.weather.route.RouteForecastScreen
import com.example.myapplication.feature.weather.route.RouteForecastUiState
import com.example.myapplication.feature.weather.route.RouteForecastViewModel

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
                onNavigateToMapHome = {
                    navController.navigate(AppDestinations.MAP_HOME) {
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
                onContinueAsGuest = viewModel::continueAsGuest,
                onNavigateToRegister = {
                    navController.navigateSingleTop(AppDestinations.REGISTER)
                },
                onLoginSuccess = {
                    viewModel.onNavigationHandled()
                    navController.navigate(AppDestinations.SPLASH) {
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
                    navController.navigate(AppDestinations.SPLASH) {
                        popUpTo(AppDestinations.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.MAP_HOME) { backStackEntry ->
            val viewModel: MapHomeViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OnResumeEffect(
                onResume = {
                    val selectedRouteId = backStackEntry.savedStateHandle.remove<String>(
                        AppDestinations.MAP_HOME_SELECTED_ROUTE_RESULT
                    )
                    val focusedWaypointId = backStackEntry.savedStateHandle.remove<String>(
                        AppDestinations.MAP_HOME_FOCUSED_WAYPOINT_RESULT
                    )
                    val shouldRefresh = backStackEntry.savedStateHandle.remove<Boolean>(
                        AppDestinations.MAP_HOME_REFRESH_RESULT
                    ) == true
                    if (selectedRouteId == null && focusedWaypointId == null && !shouldRefresh) {
                        return@OnResumeEffect
                    }
                    viewModel.loadHome(
                        selectedRouteId = selectedRouteId,
                        focusedWaypointId = focusedWaypointId,
                        infoMessage = if (focusedWaypointId != null) {
                            "Карта открыта с фокусом на выбранной остановке."
                        } else {
                            null
                        }
                    )
                }
            )

            MapHomeScreen(
                uiState = uiState,
                onRetry = viewModel::loadHome,
                onCreateRoute = viewModel::createRoute,
                onOpenSettings = {
                    navController.navigateSingleTop(AppDestinations.SETTINGS)
                },
                onOpenAccount = {
                    navController.navigateSingleTop(AppDestinations.ACCOUNT)
                },
                onOpenOfflineMaps = {
                    navController.navigateSingleTop(AppDestinations.OFFLINE_MAPS)
                },
                onSelectRoute = viewModel::selectRoute,
                onDeleteRoute = viewModel::deleteRoute,
                onClearWaypointFocus = viewModel::clearWaypointFocus,
                onOpenRouteDetails = { routeId ->
                    navController.navigateSingleTop(AppDestinations.routeDetails(routeId))
                },
                onOpenRouteEdit = { routeId ->
                    navController.navigateSingleTop(AppDestinations.routeEdit(routeId))
                },
                onOpenWaypointForecast = { routeId, waypointId ->
                    navController.navigateSingleTop(AppDestinations.weatherDetails(routeId, waypointId))
                },
                onOpenRouteForecast = { routeId ->
                    navController.navigateSingleTop(AppDestinations.routeForecast(routeId))
                },
                onShowExamples = viewModel::showExamples,
                onCreatedRouteNavigationHandled = viewModel::onCreatedRouteNavigationHandled
            )
        }

        composable(AppDestinations.OFFLINE_MAPS) {
            OfflineMapDownloadScreen(
                onBack = { navController.popBackStack() }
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
            val onBack: () -> Unit = {
                navController.popBackStackWithMapHomeRefresh(
                    routeId = routeId,
                    shouldRefreshMapHome = viewModel.uiState.value.needsMapHomeRefreshOnBack
                )
            }
            BackHandler(onBack = onBack)

            RouteDetailsScreen(
                uiState = uiState,
                onBack = onBack,
                onOpenRouteEdit = { currentRouteId ->
                    navController.navigateSingleTop(AppDestinations.routeEdit(currentRouteId))
                },
                onOpenRouteForecast = { currentRouteId ->
                    navController.navigateSingleTop(AppDestinations.routeForecast(currentRouteId))
                },
                onOpenWaypointForecast = { currentRouteId, waypointId ->
                    navController.navigateSingleTop(
                        AppDestinations.weatherDetails(
                            routeId = currentRouteId,
                            waypointId = waypointId
                        )
                    )
                },
                onRequestForecast = viewModel::requestForecast,
                onRetry = viewModel::loadRoute
            )
        }

        composable(
            route = AppDestinations.ROUTE_EDIT_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                },
                navArgument(AppDestinations.FOCUS_WAYPOINT_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val focusWaypointId = backStackEntry.arguments
                ?.getString(AppDestinations.FOCUS_WAYPOINT_ID_ARG)
            val viewModel: RouteEditViewModel = viewModel(
                factory = RouteEditViewModel.factory(routeId, focusWaypointId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val onBack: () -> Unit = {
                navController.popBackStackWithMapHomeRefresh(
                    routeId = routeId,
                    shouldRefreshMapHome = viewModel.uiState.value.needsMapHomeRefresh
                )
            }
            BackHandler(onBack = onBack)

            RouteEditScreen(
                uiState = uiState,
                onBack = onBack,
                onRouteNameChange = viewModel::onRouteNameChange,
                onRouteTypeChange = viewModel::onRouteTypeChange,
                onNewLatitudeChange = viewModel::onNewLatitudeChange,
                onNewLongitudeChange = viewModel::onNewLongitudeChange,
                onAddGeometryPoint = viewModel::addGeometryPoint,
                onUpdateSelectedGeometryPoint = viewModel::updateSelectedGeometryPoint,
                onAddGeometryPointFromMap = viewModel::addGeometryPointFromMap,
                onUpdateGeometryPointFromMap = viewModel::updateGeometryPointFromMap,
                onSelectGeometryPoint = viewModel::selectGeometryPoint,
                onRemoveGeometryPoint = viewModel::removeGeometryPoint,
                onMoveGeometryPointUp = viewModel::moveGeometryPointUp,
                onMoveGeometryPointDown = viewModel::moveGeometryPointDown,
                onStopPointToggle = viewModel::onStopPointToggle,
                onStopPointNameChange = viewModel::onStopPointNameChange,
                onStopArrivalTimeSelected = viewModel::onStopArrivalTimeSelected,
                onStopDurationHoursChange = viewModel::onStopDurationHoursChange,
                onClearGeometry = viewModel::clearGeometryPoints,
                onOpenRouteForecast = { currentRouteId ->
                    navController.navigateSingleTop(AppDestinations.routeForecast(currentRouteId))
                },
                onSave = viewModel::save,
                onRetry = viewModel::loadRoute
            )
        }

        composable(
            route = AppDestinations.ROUTE_FORECAST_PATTERN,
            arguments = listOf(
                navArgument(AppDestinations.ROUTE_ID_ARG) {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val routeId = backStackEntry.arguments
                ?.getString(AppDestinations.ROUTE_ID_ARG)
                .orEmpty()
            val viewModel: RouteForecastViewModel = viewModel(
                factory = RouteForecastViewModel.factory(routeId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val onBack: () -> Unit = {
                navController.popBackStackWithMapHomeRefresh(
                    routeId = routeId,
                    shouldRefreshMapHome = viewModel.uiState.value.needsMapHomeRefreshOnBack
                )
            }
            BackHandler(onBack = onBack)

            RouteForecastScreen(
                uiState = uiState,
                onBack = onBack,
                onRefresh = viewModel::refreshForecast,
                onOpenWaypointForecastDetails = { waypointId ->
                    navController.navigateSingleTop(AppDestinations.weatherDetails(routeId, waypointId))
                },
                onRetry = viewModel::loadForecast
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
            val onBack: () -> Unit = {
                navController.popBackStackWithMapHomeRefresh(
                    routeId = routeId,
                    shouldRefreshMapHome = viewModel.uiState.value.needsMapHomeRefreshOnBack
                )
            }
            BackHandler(onBack = onBack)

            WeatherDetailsScreen(
                uiState = uiState,
                onBack = onBack,
                onRetry = viewModel::loadForecast,
                onRefresh = viewModel::refreshForecast
            )
        }

        dialog(
            route = AppDestinations.SETTINGS,
            dialogProperties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val viewModel: SettingsViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val onBack: () -> Unit = {
                navController.popBackStackWithMapHomeRefresh(
                    routeId = "",
                    shouldRefreshMapHome = true
                )
            }
            BackHandler(onBack = onBack)

            SettingsScreen(
                uiState = uiState,
                onBack = onBack,
                onLogout = viewModel::logout,
                onDemoDataEnabledChange = viewModel::onDemoDataEnabledChange,
                onLogoutSuccess = {
                    viewModel.onLogoutHandled()
                    navController.navigate(AppDestinations.LOGIN) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        dialog(
            route = AppDestinations.ACCOUNT,
            dialogProperties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val viewModel: AccountViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OnResumeEffect(onResume = viewModel::reload)
            LaunchedEffect(uiState.backupRestoreCompleted) {
                if (uiState.backupRestoreCompleted) {
                    navController.markMapHomeForRefresh()
                    viewModel.onBackupRestoreHandled()
                }
            }

            AccountScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSyncNow = viewModel::syncNow,
                onExportBackup = viewModel::exportBackup,
                onImportBackupFromDocument = viewModel::importBackupFromDocument,
                onLogout = viewModel::logout,
                onOpenSettings = {
                    navController.navigateSingleTop(AppDestinations.SETTINGS)
                },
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

private fun NavHostController.navigateSingleTop(route: String) {
    if (currentBackStackEntry?.destination?.route == route) return
    navigate(route) {
        launchSingleTop = true
    }
}

private fun NavHostController.markMapHomeRouteForRefresh(routeId: String) {
    runCatching {
        getBackStackEntry(AppDestinations.MAP_HOME)
            .savedStateHandle[AppDestinations.MAP_HOME_SELECTED_ROUTE_RESULT] = routeId
    }
}

private fun NavHostController.markMapHomeForRefresh() {
    runCatching {
        getBackStackEntry(AppDestinations.MAP_HOME)
            .savedStateHandle[AppDestinations.MAP_HOME_REFRESH_RESULT] = true
    }
}

private fun NavHostController.popBackStackWithMapHomeRefresh(
    routeId: String,
    shouldRefreshMapHome: Boolean
) {
    if (shouldRefreshMapHome) markMapHomeRouteForRefresh(routeId)
    popBackStack()
}

private val RouteDetailsUiState.needsMapHomeRefreshOnBack: Boolean
    get() = (this as? RouteDetailsUiState.Content)?.needsMapHomeRefresh == true

private val RouteForecastUiState.needsMapHomeRefreshOnBack: Boolean
    get() = (this as? RouteForecastUiState.Content)?.needsMapHomeRefresh == true

private val WeatherDetailsUiState.needsMapHomeRefreshOnBack: Boolean
    get() = (this as? WeatherDetailsUiState.Content)?.needsMapHomeRefresh == true
