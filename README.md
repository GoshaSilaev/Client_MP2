# Мобильная часть ВКР: Android-приложение планирования маршрутов

README оформлен как краткий технический отчёт по мобильной части выпускной
квалификационной работы. В документ включены только ключевые листинги, которые
показывают суть реализации: архитектура, локальное хранение, работа с картой,
прогноз, синхронизация и офлайн-карты.

Полный исходный код находится в каталоге `app/src/main/java/com/example/myapplication`.
Листинги ниже сокращены до смысловых фрагментов.

## 1. Назначение работы

Цель мобильного приложения - дать пользователю инструмент для планирования
туристического маршрута, выбора ключевых точек, получения прогноза погоды и
просмотра сохранённых данных без постоянного подключения к сети.

Приложение решает следующие задачи:

- отображение интерактивной карты;
- ручное построение маршрута как полилинии;
- добавление, удаление и перемещение точек маршрута;
- выделение ключевых точек для прогноза;
- выбор даты, времени и длительности стоянки;
- расчёт протяжённости маршрута;
- получение прогноза через сервер;
- отображение агрегированного прогноза и прогнозов источников;
- хранение маршрутов, точек и последнего прогноза локально;
- синхронизация маршрутов между устройствами;
- загрузка выбранной области карты в кэш для офлайн-просмотра.

## 2. Объект и предмет разработки

Объект разработки - мобильное приложение для сопровождения туристических
маршрутов.

Предмет разработки - Android-клиент с картографическим интерфейсом, локальным
хранилищем, синхронизацией и интеграцией с backend-прогнозом.

## 3. Технологический стек

| Компонент | Использование |
|---|---|
| Kotlin | основной язык приложения |
| Android Gradle Plugin | сборка Android-проекта |
| Jetpack Compose | декларативный UI |
| Material 3 | UI-компоненты |
| Navigation Compose | навигация между экранами |
| ViewModel + Flow | состояние экранов |
| Coroutines | асинхронные операции |
| Room | локальная база данных |
| DataStore | настройки приложения |
| EncryptedSharedPreferences | безопасное хранение токена |
| Retrofit + OkHttp | HTTP-клиент backend |
| osmdroid | карта и кэш тайлов |
| JUnit | unit-тесты |

Проект собирается под актуальный SDK и JDK 25:

```kotlin
android {
    compileSdk {
        version = release(37)
    }
    buildToolsVersion = "37.0.0"
    defaultConfig {
        minSdk = 24
        targetSdk = 37
    }
}

kotlin {
    jvmToolchain(25)
}
```

## 4. Архитектура

Приложение построено по MVVM и offline-first подходу:

```text
Screen (Compose)
  -> ViewModel
    -> UseCase / Repository interface
      -> Room / Retrofit / DataStore / Secure storage
```

Главный принцип: локальная Room-база является основным источником данных для UI.
Backend используется для авторизации, прогноза и синхронизации, но сохранённые
данные можно просматривать без сети.

## 5. Структура проекта

```text
app/src/main/java/com/example/myapplication
├── core          # AppContainer и общие зависимости
├── data          # Room, Retrofit, auth, sync, backup, weather
├── domain        # use case и доменная логика
├── feature       # экраны и ViewModel
├── model         # доменные модели
├── navigation    # маршруты Navigation Compose
└── ui            # переиспользуемые Compose-компоненты и карты
```

## 6. Сборка зависимостей

Для ВКР выбран ручной DI через `AppContainer`. Это снижает инфраструктурную
сложность и делает зависимости видимыми без Hilt/Koin.

**Листинг 1. Центральная сборка зависимостей**

Файл: `app/src/main/java/com/example/myapplication/core/di/AppContainer.kt`

```kotlin
object AppContainer {
    private lateinit var appContext: Context

    fun init(context: Context) {
        if (!::appContext.isInitialized) {
            appContext = context.applicationContext
        }
    }

    private val database: AppDatabase by lazy {
        AppDatabase.create(requireContext())
    }

    val routesRepository: RoutesRepository by lazy {
        RoomRoutesRepository(
            routeDao = database.routeDao(),
            routeDeletionDao = database.routeDeletionDao(),
            demoSeedInitializer = demoSeedInitializer,
        )
    }

    val weatherRepository: WeatherRepository by lazy {
        RoomWeatherRepository(
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
            weatherForecastDao = database.weatherForecastDao(),
            settingsRepository = settingsRepository,
            authRepository = authRepository,
            backendForecastDataSource = backendForecastDataSource,
        )
    }

    val syncRepository: SyncRepository by lazy {
        BackendSyncRepository(
            syncApi = backendApiFactory.syncApi,
            routeSnapshotStore = routeSnapshotStore,
            routeDao = database.routeDao(),
            waypointDao = database.waypointDao(),
        )
    }
}
```

## 7. Локальное хранение

Room хранит:

- профили пользователей;
- маршруты;
- удалённые маршруты для sync tombstone;
- ключевые точки;
- прогнозы погоды.

**Листинг 2. Room Database**

Файл: `app/src/main/java/com/example/myapplication/data/local/db/AppDatabase.kt`

```kotlin
@Database(
    entities = [
        UserProfileEntity::class,
        RouteEntity::class,
        RouteDeletionEntity::class,
        WaypointEntity::class,
        WeatherForecastEntity::class,
    ],
    version = 9,
    exportSchema = false,
)
@TypeConverters(GeoPointListConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun routeDao(): RouteDao
    abstract fun routeDeletionDao(): RouteDeletionDao
    abstract fun waypointDao(): WaypointDao
    abstract fun weatherForecastDao(): WeatherForecastDao
}
```

**Листинг 3. Миграция для стоянок и прогноза на диапазон**

```kotlin
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE waypoints ADD COLUMN estimatedDepartureTime INTEGER")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN forecastWindowStart INTEGER")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN forecastWindowEnd INTEGER")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN worstForecastTime INTEGER")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN temperatureMinC REAL")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN temperatureMaxC REAL")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN windSpeedMinMs REAL")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN windSpeedMaxMs REAL")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN coverageWarning TEXT")
    }
}
```

## 8. Работа с маршрутом

Маршрут задаётся пользователем вручную как последовательность точек. Автоматическая
прокладка по дорожному графу не используется, что соответствует базовой версии
требований ВКР.

ViewModel хранит редактируемую геометрию, выбранную точку и параметры остановки.
При сохранении геометрии ключевые точки синхронизируются с точками маршрута.

**Листинг 4. Сохранение маршрута и ключевых точек**

Файл: `app/src/main/java/com/example/myapplication/feature/route/edit/RouteEditViewModel.kt`

```kotlin
fun save() {
    viewModelScope.launch {
        val geometry = uiState.value.points
        val route = routeDraft(
            name = uiState.value.routeName,
            type = uiState.value.routeType,
            geometry = geometry,
            totalDistanceKm = DistanceCalculator.routeLengthKm(geometry),
        )

        val savedRoute = routesRepository.save(route)
        syncStopWaypoints(
            routeId = savedRoute.id,
            oldGeometry = previousGeometry,
            newGeometry = geometry,
            stopIndexes = uiState.value.stopPointIndexes,
        )
    }
}
```

## 9. Карта

Для отображения карты используется osmdroid. В проекте есть отдельные компоненты
для просмотра маршрута и редактирования:

- `OsmRouteMap` - просмотр маршрута, маркеров и погодных статусов;
- `OsmEditorMap` - редактирование геометрии;
- `OfflineMapDownloadScreen` - выбор области и загрузка тайлов.

## 10. Загрузка офлайн-карты

Пользователь выбирает прямоугольник или квадрат на карте, масштабирует карту и
загружает выбранную область в tile cache osmdroid.

**Листинг 5. Расчёт области загрузки**

Файл: `app/src/main/java/com/example/myapplication/feature/map/offline/OfflineMapDownloadScreen.kt`

```kotlin
private fun computeSelectionBounds(
    view: MapView,
    shape: SelectionShape,
    selectionScale: Float,
): OfflineMapSelectionBounds? {
    val (selectionWidth, selectionHeight) = selectionSizePx(
        viewWidth = view.width,
        viewHeight = view.height,
        shape = shape,
        selectionScale = selectionScale,
    )

    val northWest = view.projection.fromPixels(left, top)
    val southEast = view.projection.fromPixels(right, bottom)

    return OfflineMapSelectionBounds(
        boundingBox = BoundingBox(north, east, south, west),
        currentZoom = view.zoomLevelDouble.roundToInt(),
        minZoom = currentZoom - 1,
        maxZoom = currentZoom + EXTRA_DOWNLOAD_ZOOMS,
    )
}
```

**Листинг 6. Загрузка тайлов с безопасным обновлением UI**

```kotlin
fun scheduleSelectionUpdate() {
    selectionUpdateJob?.cancel()
    selectionUpdateJob = coroutineScope.launch {
        delay(80L)
        val bounds = computeSelectionBounds(mapView, shape, selectionScale)
        val tileCount = withContext(Dispatchers.Default) {
            cacheManager?.possibleTilesInArea(bounds.boundingBox, bounds.minZoom, bounds.maxZoom) ?: 0
        }
        selection = bounds.toSelection(tileCount)
    }
}

activeTask = cacheManager.downloadAreaAsyncNoUI(
    context.applicationContext,
    selectedArea.boundingBox,
    selectedArea.minZoom,
    selectedArea.maxZoom,
    object : CacheManager.CacheManagerCallback {
        override fun updateProgress(progress: Int, currentZoom: Int, zoomMin: Int, zoomMax: Int) {
            postToMain {
                downloadState = OfflineDownloadState.Downloading(
                    totalTiles = totalTiles,
                    completedTiles = progress,
                    currentZoom = currentZoom,
                    minZoom = zoomMin,
                    maxZoom = zoomMax,
                )
            }
        }
    },
)
```

## 11. Прогноз погоды

В режиме аккаунта прогноз запрашивается через backend. В гостевом режиме и при
fallback-сценариях используется локальный mock-прогноз, чтобы приложение можно
было демонстрировать без сервера.

**Листинг 7. Обновление прогноза маршрута**

Файл: `app/src/main/java/com/example/myapplication/data/weather/RoomWeatherRepository.kt`

```kotlin
override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
    val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
    if (waypointIds.isEmpty()) return emptyList()

    val remoteRefresh = refreshRouteFromBackendIfAvailable(routeId)
    if (remoteRefresh != null) return remoteRefresh

    return waypointIds.map { waypointId ->
        val waypoint = waypointDao.getWaypointById(waypointId)
        val bundle = createBundleForWaypoint(
            waypoint = waypoint,
            routeType = resolveRouteType(routeId),
            timing = MockForecastTimeResolver.resolve(
                now = System.currentTimeMillis(),
                estimatedArrivalTime = waypoint.estimatedArrivalTime,
            ),
            scenario = resolveScenario(waypointId, currentMockMode()),
        )
        persistBundle(bundle)
        bundle
    }
}
```

**Листинг 8. Сохранение полученного прогноза**

```kotlin
private suspend fun persistBundle(bundle: WaypointForecastBundle) {
    weatherForecastDao.deleteByWaypointId(bundle.waypointId)

    val entities = bundle.sourceForecasts
        .plus(listOfNotNull(bundle.aggregatedForecast))
        .map { forecast -> forecast.toEntity() }

    weatherForecastDao.insertAll(entities)
}
```

## 12. Интеграция с backend

Backend URL задаётся через `BuildConfig`.

```kotlin
debug {
    buildConfigField(
        "String",
        "BACKEND_BASE_URL",
        "\"http://10.0.2.2:8080/\"",
    )
    buildConfigField(
        "String",
        "BACKEND_FALLBACK_BASE_URLS",
        "\"http://10.0.2.2:8080/,http://127.0.0.1:8080/\"",
    )
}
```

`10.0.2.2` - адрес host-машины из Android emulator в NAT-режиме. В mirrored
networking локальный backend доступен как `127.0.0.1`. Debug-сборка пробует оба
адреса и запоминает рабочий.

**Листинг 9. Retrofit factory**

Файл: `app/src/main/java/com/example/myapplication/data/remote/BackendApiFactory.kt`

```kotlin
class BackendApiFactory(
    sessionStore: AuthSessionStore,
) {
    private val client = OkHttpClient.Builder()
        .addInterceptor(AuthTokenInterceptor(sessionStore))
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BACKEND_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val forecastApi: ForecastApi by lazy { retrofit.create(ForecastApi::class.java) }
    val syncApi: SyncApi by lazy { retrofit.create(SyncApi::class.java) }
}
```

## 13. Синхронизация

Синхронизация работает с маршрутами и ключевыми точками. Прогнозы не
синхронизируются как постоянные данные: они могут быть повторно запрошены с
backend.

Общий сценарий:

1. Клиент получает snapshot `/api/sync/routes`.
2. Локальные изменения отправляются через `/api/sync/routes/push`.
3. Удаления отправляются через `/api/sync/routes/delete`.
4. Сервер возвращает соответствие локальных и серверных id.
5. Клиент обновляет Room.

**Листинг 10. Общая схема sync**

Файл: `app/src/main/java/com/example/myapplication/data/sync/BackendSyncRepository.kt`

```kotlin
override suspend fun syncAll(): Result<SyncResult> = withContext(Dispatchers.IO) {
    runCatching {
        val remoteBefore = syncApi.getRoutes()
        val localSnapshot = routeSnapshotStore.loadLocalSnapshot()

        val deleteResult = pushLocalDeletions()
        val pushResult = pushLocalRoutes(localSnapshot)

        val remoteAfter = syncApi.getRoutes()
        mergeRemoteRoutes(remoteAfter)

        SyncResult(
            uploadedRoutes = pushResult.uploaded,
            downloadedRoutes = remoteAfter.routes.size,
            deletedRoutes = deleteResult.deleted,
        )
    }
}
```

## 14. Учётная запись и безопасность

Приложение поддерживает:

- регистрацию;
- вход;
- гостевой режим;
- хранение access token;
- хранение профиля пользователя;
- синхронизацию после авторизации.

Токен хранится в `EncryptedSharedPreferences`. При сетевых запросах interceptor
добавляет `Authorization: Bearer ...`.

## 15. Визуализация прогноза

Прогноз отображается:

- на карте через маркеры ключевых точек;
- в карточке выбранной точки;
- на экране прогноза маршрута;
- на экране детального прогноза.

Поддерживаются статусы:

- `FAVORABLE` - благоприятно;
- `ATTENTION` - внимание;
- `DANGEROUS` - опасно.

Для водных маршрутов дополнительно отображаются параметры волнения, если они
доступны во внешнем API и пришли через backend.

## 16. Соответствие функциональным требованиям

| Требование | Реализация |
|---|---|
| Интерактивная карта | osmdroid, `OsmRouteMap`, `OsmEditorMap` |
| Построение полилинии | ручное добавление/перемещение точек |
| Редактирование маршрута | `RouteEditScreen`, `RouteEditViewModel` |
| Длина маршрута | `DistanceCalculator` |
| Ключевые точки | waypoint с временем прихода/ухода |
| Прогноз по точкам | `RefreshRouteForecastUseCase`, backend API |
| Агрегированный прогноз | backend возвращает `aggregatedForecast` |
| Прогнозы источников | backend возвращает `forecastsBySource` |
| Автономный просмотр | Room хранит маршруты и последний прогноз |
| Синхронизация | `BackendSyncRepository` |
| Офлайн-карта | `OfflineMapDownloadScreen` |

## 17. Сборка и запуск

Требуется Android SDK. Для проверки сборки:

```bash
bash ./gradlew :app:testDebugUnitTest
bash ./gradlew :app:assembleDebug
```

Если backend запущен локально:

```bash
cd ../android-backend
./gradlew run
```

Затем debug-приложение в emulator обращается к одному из адресов:

```text
http://10.0.2.2:8080/
http://127.0.0.1:8080/
```

## 18. Тестирование

Unit-тестами покрыты:

- mapping DTO backend;
- refresh прогноза;
- sync mapping;
- логика редактирования маршрута;
- работа ViewModel;
- fallback-сценарии прогноза.

Команда:

```bash
bash ./gradlew :app:testDebugUnitTest
```

## 19. Ограничения

Текущая версия сознательно не реализует:

- автоматическую прокладку маршрута по дорожному графу;
- полноценный конфликт-merge между несколькими устройствами;
- синхронизацию прогнозов как постоянных данных;
- push-уведомления о неблагоприятной погоде;
- фоновое периодическое обновление прогноза.

Эти ограничения соответствуют базовой версии проекта и могут быть вынесены в
дальнейшее развитие.

## 20. Итоги

В результате разработано Android-приложение, которое:

- отображает карту и маршрут;
- позволяет редактировать маршрут и ключевые точки;
- считает длину маршрута;
- получает погодный прогноз через сервер;
- показывает агрегированный прогноз и прогнозы источников;
- хранит данные локально;
- работает в guest/account режимах;
- синхронизирует маршруты через backend;
- позволяет скачивать выбранную область карты для офлайн-просмотра.

Мобильная часть соответствует требованиям ВКР и демонстрирует законченную
архитектуру Android-клиента с UI, локальной базой, сетевой интеграцией,
автономным режимом и тестами.
