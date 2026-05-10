package com.example.myapplication.core.di

import android.content.Context
import com.example.myapplication.data.auth.AuthSessionStore
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.BackendAuthRepository
import com.example.myapplication.data.auth.MockAccountStore
import com.example.myapplication.data.auth.SecureMockAccountStore
import com.example.myapplication.data.backup.LocalRouteBackupRepository
import com.example.myapplication.data.backup.RouteBackupRepository
import com.example.myapplication.data.backup.RouteSnapshotStore
import com.example.myapplication.data.local.db.AppDatabase
import com.example.myapplication.data.local.seed.DemoSeedInitializer
import com.example.myapplication.data.offline.OfflineMapRegionRepository
import com.example.myapplication.data.offline.RoomOfflineMapRegionRepository
import com.example.myapplication.data.routes.RoomRoutesRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.remote.BackendApiFactory
import com.example.myapplication.data.settings.DataStoreSettingsRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.sync.BackendSyncRepository
import com.example.myapplication.data.sync.SyncRepository
import com.example.myapplication.data.userprofile.RoomUserProfilesRepository
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.data.waypoints.RoomWaypointsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.RoomWeatherRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.data.weather.remote.BackendForecastDataSource
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.usecase.GetRouteWeatherSummaryUseCase
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
import com.example.myapplication.domain.usecase.RefreshRouteForecastUseCase

object AppContainer {

    private lateinit var appContext: Context

    fun init(context: Context) {
        if (!::appContext.isInitialized) {
            appContext = context.applicationContext
        }
    }

    private fun requireContext(): Context {
        check(::appContext.isInitialized) {
            "AppContainer.init(context) must be called before use"
        }
        return appContext
    }

    private val database: AppDatabase by lazy {
        AppDatabase.create(requireContext())
    }

    val settingsRepository: SettingsRepository by lazy {
        DataStoreSettingsRepository(requireContext())
    }

    private val authSessionStore: AuthSessionStore by lazy {
        com.example.myapplication.data.auth.SecureSessionStore(requireContext())
    }

    private val mockAccountStore: MockAccountStore by lazy {
        SecureMockAccountStore(requireContext())
    }

    private val backendApiFactory: BackendApiFactory by lazy {
        BackendApiFactory(sessionStore = authSessionStore)
    }

    private val demoSeedInitializer: DemoSeedInitializer by lazy {
        DemoSeedInitializer(
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
            settingsRepository = settingsRepository
        )
    }

    val userProfilesRepository: UserProfilesRepository by lazy {
        RoomUserProfilesRepository(userProfileDao = database.userProfileDao())
    }

    val authRepository: AuthRepository by lazy {
        BackendAuthRepository(
            authApi = backendApiFactory.authApi,
            sessionStore = authSessionStore,
            userProfilesRepository = userProfilesRepository
        )
    }
    val routesRepository: RoutesRepository by lazy {
        RoomRoutesRepository(
            routeDao = database.routeDao(),
            routeDeletionDao = database.routeDeletionDao(),
            demoSeedInitializer = demoSeedInitializer
        )
    }
    val waypointsRepository: WaypointsRepository by lazy {
        RoomWaypointsRepository(
            waypointDao = database.waypointDao(),
            routeDao = database.routeDao()
        )
    }

    val weatherRepository: WeatherRepository by lazy {
        RoomWeatherRepository(
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
            weatherForecastDao = database.weatherForecastDao(),
            settingsRepository = settingsRepository,
            authRepository = authRepository,
            backendForecastDataSource = backendForecastDataSource
        )
    }

    private val backendForecastDataSource: BackendForecastDataSource by lazy {
        BackendForecastDataSource(forecastApi = backendApiFactory.forecastApi)
    }

    val offlineMapRegionRepository: OfflineMapRegionRepository by lazy {
        RoomOfflineMapRegionRepository(dao = database.offlineMapRegionDao())
    }

    val routeBackupRepository: RouteBackupRepository by lazy {
        LocalRouteBackupRepository(
            context = requireContext(),
            snapshotStore = routeSnapshotStore
        )
    }

    private val routeSnapshotStore: RouteSnapshotStore by lazy {
        RouteSnapshotStore(
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
            weatherForecastDao = database.weatherForecastDao()
        )
    }

    val getRoutesWithWaypointCountUseCase: GetRoutesWithWaypointCountUseCase by lazy {
        GetRoutesWithWaypointCountUseCase(
            routesRepository = routesRepository,
            waypointsRepository = waypointsRepository
        )
    }

    val getRouteWeatherSummaryUseCase: GetRouteWeatherSummaryUseCase by lazy {
        GetRouteWeatherSummaryUseCase(weatherRepository = weatherRepository)
    }

    val syncRepository: SyncRepository by lazy {
        BackendSyncRepository(
            syncApi = backendApiFactory.syncApi,
            authRepository = authRepository,
            userProfilesRepository = userProfilesRepository,
            routeSnapshotStore = routeSnapshotStore,
            routeDao = database.routeDao(),
            routeDeletionDao = database.routeDeletionDao(),
            waypointDao = database.waypointDao(),
            settingsRepository = settingsRepository
        )
    }

    val refreshRouteForecastUseCase: RefreshRouteForecastUseCase by lazy {
        RefreshRouteForecastUseCase(weatherRepository = weatherRepository)
    }

    val getWaypointForecastBundleUseCase: GetWaypointForecastBundleUseCase by lazy {
        GetWaypointForecastBundleUseCase(weatherRepository = weatherRepository)
    }
}
