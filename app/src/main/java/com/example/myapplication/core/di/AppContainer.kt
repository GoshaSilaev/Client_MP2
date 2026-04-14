package com.example.myapplication.core.di

import android.content.Context
import com.example.myapplication.data.auth.AuthSessionStore
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.FakeAuthRepository
import com.example.myapplication.data.backup.LocalRouteBackupRepository
import com.example.myapplication.data.backup.RouteBackupRepository
import com.example.myapplication.data.local.db.AppDatabase
import com.example.myapplication.data.local.seed.DemoSeedInitializer
import com.example.myapplication.data.routes.RoomRoutesRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.DataStoreSettingsRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.sync.FakeSyncRepository
import com.example.myapplication.data.sync.SyncRepository
import com.example.myapplication.data.userprofile.RoomUserProfilesRepository
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.data.waypoints.RoomWaypointsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.RoomWeatherRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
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
        FakeAuthRepository(
            sessionStore = authSessionStore,
            userProfilesRepository = userProfilesRepository
        )
    }
    val routesRepository: RoutesRepository by lazy {
        RoomRoutesRepository(
            routeDao = database.routeDao(),
            demoSeedInitializer = demoSeedInitializer
        )
    }
    val waypointsRepository: WaypointsRepository by lazy {
        RoomWaypointsRepository(
            waypointDao = database.waypointDao(),
            routeDao = database.routeDao()
        )
    }

    private val retrofit: retrofit2.Retrofit by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()
    }

    private val openMeteoApi: com.example.myapplication.data.remote.OpenMeteoApi by lazy {
        retrofit.create(com.example.myapplication.data.remote.OpenMeteoApi::class.java)
    }

    val weatherRepository: WeatherRepository by lazy {
        com.example.myapplication.data.weather.OfflineFirstWeatherRepository(
            openMeteoApi = openMeteoApi,
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
            weatherForecastDao = database.weatherForecastDao()
        )
    }

    val routeBackupRepository: RouteBackupRepository by lazy {
        LocalRouteBackupRepository(
            context = requireContext(),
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

    private val syncApi: com.example.myapplication.data.remote.sync.SyncApi by lazy {
        retrofit.create(com.example.myapplication.data.remote.sync.SyncApi::class.java)
    }

    val syncRepository: SyncRepository by lazy {
        com.example.myapplication.data.sync.NetworkSyncRepository(
            authRepository = authRepository,
            userProfilesRepository = userProfilesRepository,
            syncApi = syncApi,
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao()
        )
    }

    val refreshRouteForecastUseCase: RefreshRouteForecastUseCase by lazy {
        RefreshRouteForecastUseCase(weatherRepository = weatherRepository)
    }

    val getWaypointForecastBundleUseCase: GetWaypointForecastBundleUseCase by lazy {
        GetWaypointForecastBundleUseCase(weatherRepository = weatherRepository)
    }
}
