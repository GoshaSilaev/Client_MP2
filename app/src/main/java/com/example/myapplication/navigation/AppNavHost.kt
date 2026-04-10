package com.example.myapplication.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.example.myapplication.feature.routes.RoutesListScreen
import com.example.myapplication.feature.routes.RoutesListViewModel
import com.example.myapplication.feature.splash.SplashScreen
import com.example.myapplication.feature.splash.SplashViewModel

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
            val routeId = backStackEntry.arguments?.getString(AppDestinations.ROUTE_ID_ARG).orEmpty()
            PlaceholderScreen(
                title = "Route Details / Map",
                description = "Заглушка экрана маршрута. routeId=$routeId",
                buttonText = "Назад",
                onButtonClick = { navController.popBackStack() }
            )
        }

        composable(AppDestinations.SETTINGS) {
            PlaceholderScreen(
                title = "Settings",
                description = "Заглушка. Реализация настроек на следующем шаге.",
                buttonText = "Назад",
                onButtonClick = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    description: String,
    buttonText: String,
    onButtonClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 12.dp)
        )
        Button(
            onClick = onButtonClick,
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Text(buttonText)
        }
    }
}
