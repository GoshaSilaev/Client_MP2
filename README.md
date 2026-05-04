# Route Planner

Android-приложение для планирования туристических маршрутов, отметки остановок и просмотра прогноза погоды по маршруту.

Проект учебный. Код специально держится проще production-уровня: ручной DI вместо Hilt, прямые repository-интерфейсы вместо сложной модульности, минимальный набор доменных use case. Цель - стабильная работа, понятная архитектура и возможность быстро защитить, доработать и протестировать проект.

## Назначение документа

Этот README выполняет роль технического отчета по мобильной части дипломного проекта. Документ описывает не только структуру каталогов, но и инженерные решения: почему выбран такой набор технологий, как устроены слои приложения, как данные проходят от пользовательского действия до локальной базы или backend, где находятся ключевые фрагменты реализации и какие ограничения осознанно оставлены для учебного проекта.

Документ можно использовать как:

- краткое описание разработанного приложения для руководителя;
- техническую карту кодовой базы;
- пояснительную часть к архитектуре;
- чеклист для дальнейшей доработки;
- основу для раздела диплома о реализации мобильного клиента.

## Постановка задачи

Цель мобильной части проекта - разработать Android-приложение, позволяющее пользователю планировать маршрут, отмечать остановки на точках маршрута, получать прогноз погоды по остановкам и сохранять данные локально с возможностью синхронизации через backend.

Объект разработки - мобильное приложение для планирования туристических маршрутов.

Предмет разработки - архитектура Android-клиента, локальное хранение маршрутов/точек/прогнозов, интеграция с backend и пользовательские сценарии работы с картой.

Основные задачи:

1. Реализовать авторизацию и гостевой режим.
2. Реализовать CRUD маршрутов.
3. Реализовать редактирование точек маршрута на карте.
4. Реализовать отметку точки маршрута как остановки.
5. Реализовать выбор времени прохождения остановки и длительности стоянки.
6. Реализовать расчет длины маршрута.
7. Реализовать отображение и обновление прогноза погоды.
8. Реализовать offline-first хранение данных.
9. Реализовать backup/import локальных данных.
10. Реализовать синхронизацию маршрутов с backend.
11. Покрыть ключевую доменную и ViewModel-логику тестами.

Практический результат - работающее Android-приложение, которое можно запускать отдельно в guest mode или вместе с backend в account mode.

## Статус проекта

Сейчас приложение умеет:

- запускаться в гостевом режиме и в режиме аккаунта;
- регистрировать и логинить пользователя через backend;
- хранить активную сессию и access token в `EncryptedSharedPreferences`;
- создавать, редактировать, удалять маршруты;
- редактировать геометрию маршрута вручную и через карту;
- считать длину маршрута;
- создавать, редактировать, удалять и переупорядочивать точки маршрута;
- отмечать любую точку маршрута как остановку для прогноза;
- выбирать дату и время прохождения остановки через date picker + native Android `TimePicker`;
- задавать длительность стоянки в часах, чтобы прогноз строился на временной диапазон;
- выбирать координаты точки на карте;
- показывать главную карту с выбранным маршрутом, остановками и погодными индикаторами;
- открывать прогноз остановки прямо по нажатию на маркер карты;
- показывать прогноз по маршруту, по остановке и по диапазону стоянки;
- получать прогноз через backend для account mode;
- использовать локальный demo-прогноз для guest/fallback/demo сценариев;
- не создавать demo-маршруты автоматически: примеры включаются кнопкой на пустом списке или в настройках;
- сохранять маршруты, остановки и последний прогноз в Room;
- экспортировать и импортировать локальный backup в JSON;
- синхронизировать маршруты и остановки с backend через `/api/sync/routes`;
- корректно переживать быстрые переходы между экранами без постоянного пересоздания тяжелых карт;
- запускать unit/instrumented проверки Gradle.

Backend лежит рядом в `../diplom2-back`. Debug-сборка Android ходит на `http://10.0.2.2:8080/`, что соответствует `localhost:8080` на машине, где запущен Android emulator.

## Технологии

- Kotlin
- Android Gradle Plugin
- Jetpack Compose
- Material 3
- Navigation Compose
- Lifecycle ViewModel
- Kotlin Coroutines / Flow
- Room
- DataStore Preferences
- Retrofit
- OkHttp
- Gson converter
- EncryptedSharedPreferences
- osmdroid
- JUnit
- AndroidX Test

## Архитектура

Основная схема:

```text
Activity/Application
  -> Navigation
    -> Screen + ViewModel
      -> UseCase / domain helper
        -> Repository interface
          -> Room / DataStore / Secure storage / Retrofit / mock source
```

Слои:

- `model` - чистые доменные модели приложения.
- `feature` - UI-экраны, UI state и ViewModel по пользовательским сценариям.
- `domain` - расчет расстояний, погодная логика, sync-логика, use case, валидация.
- `data` - конкретные источники данных: Room, backend, settings, auth, backup, sync, mock.
- `navigation` - маршруты Navigation Compose и правила переходов.
- `ui` - переиспользуемые Compose-компоненты, карты, форматтеры, тема.
- `core` - ручная сборка зависимостей и технические утилиты.

Почему так:

- MVVM хорошо ложится на Compose: экран читает immutable `UiState`, действия уходят во ViewModel.
- Repository скрывает источник данных. UI не знает, пришли данные из Room, backend или mock.
- Use case оставлены только там, где есть отдельный сценарий или доменная сборка данных.
- Ручной `AppContainer` проще для учебного проекта, чем Hilt/Koin.
- Offline-first поведение проще тестировать: Room остается основным локальным источником.
- Backend используется как внешний источник аккаунта, прогноза и sync, но приложение не падает без него в guest/fallback сценариях.

## Ключевые решения с фрагментами кода

Ниже приведены фрагменты кода, важные для понимания реализации. Это не полный листинг файлов, а опорные части, показывающие архитектурные решения.

### 1. Инициализация приложения

Приложение имеет одну `Activity`. Все экраны строятся через Compose и Navigation Compose. Глобальные зависимости инициализируются в `Application`.

Файл: `RoutePlannerApplication.kt`

```kotlin
class RoutePlannerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Logger.isDebug = BuildConfig.DEBUG
        AppContainer.init(this)
    }
}
```

Пояснение:

- `Application` используется для одноразовой инициализации зависимостей;
- `Logger.isDebug` зависит от типа сборки;
- `AppContainer.init(this)` сохраняет application context, чтобы не держать ссылку на Activity.

Файл: `MainActivity.kt`

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RoutePlannerApp()
                }
            }
        }
    }
}
```

Пояснение:

- `MainActivity` не содержит бизнес-логики;
- вся навигация находится внутри `RoutePlannerApp`;
- это снижает связанность и упрощает тестирование ViewModel отдельно от Activity.

### 2. Ручной DI вместо DI-фреймворка

Для учебного проекта выбран простой service locator. Это уменьшает количество инфраструктурного кода и делает зависимости явно видимыми.

Файл: `core/di/AppContainer.kt`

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
}
```

Пояснение:

- `by lazy` откладывает создание тяжелых объектов до первого использования;
- ViewModel получают зависимости через factory или напрямую из `AppContainer`;
- подход проще Hilt, но для текущего размера проекта достаточен;
- минус подхода - глобальное состояние, поэтому для крупных production-проектов лучше DI-фреймворк.

### 3. MVVM и однонаправленный поток действий

Экран не меняет данные напрямую. Пользовательское действие уходит во ViewModel, ViewModel меняет `UiState`, экран перерисовывается.

Общая схема:

```text
Button click
  -> ViewModel method
    -> Repository / UseCase
      -> StateFlow<UiState>
        -> Compose recomposition
```

Типичный ViewModel-подход:

```kotlin
private val _uiState = MutableStateFlow<RouteEditUiState>(RouteEditUiState.Loading)
val uiState: StateFlow<RouteEditUiState> = _uiState
```

Пояснение:

- наружу отдается только `StateFlow`, а не mutable state;
- экран не может случайно изменить состояние;
- обновление состояния централизовано во ViewModel.

### 4. Навигация и обновление главной карты только при изменениях

Ранее частое пересоздание карты приводило к зависаниям/белому экрану при быстрых переходах. Поэтому reload главной карты выполняется только когда дочерний экран реально изменил маршрут или точку.

Файл: `navigation/AppNavHost.kt`

```kotlin
private fun NavHostController.markMapHomeRouteForRefresh(routeId: String) {
    runCatching {
        getBackStackEntry(AppDestinations.MAP_HOME)
            .savedStateHandle[AppDestinations.MAP_HOME_SELECTED_ROUTE_RESULT] = routeId
    }
}

private fun NavHostController.popBackStackWithMapHomeRefresh(
    routeId: String,
    shouldRefreshMapHome: Boolean
) {
    if (shouldRefreshMapHome) markMapHomeRouteForRefresh(routeId)
    popBackStack()
}
```

Пояснение:

- `savedStateHandle` используется как канал результата между экранами;
- `shouldRefreshMapHome` защищает от лишних reload;
- `runCatching` нужен, чтобы back не падал, если `MAP_HOME` отсутствует в back stack.

Файл: `navigation/AppNavHost.kt`

```kotlin
OnResumeEffect(
    onResume = {
        val selectedRouteId = backStackEntry.savedStateHandle.remove<String>(
            AppDestinations.MAP_HOME_SELECTED_ROUTE_RESULT
        )
        val focusedWaypointId = backStackEntry.savedStateHandle.remove<String>(
            AppDestinations.MAP_HOME_FOCUSED_WAYPOINT_RESULT
        )
        if (selectedRouteId == null && focusedWaypointId == null) {
            return@OnResumeEffect
        }
        viewModel.loadHome(
            selectedRouteId = selectedRouteId,
            focusedWaypointId = focusedWaypointId
        )
    }
)
```

Пояснение:

- значения удаляются через `remove`, поэтому один result применяется один раз;
- если result нет, карта не трогается;
- это снижает нагрузку на osmdroid и уменьшает риск UI freeze.

### 5. Локальная база данных и миграции

Room используется как основной источник локального состояния. Даже при backend-интеграции приложение сначала сохраняет важные данные локально.

Файл: `data/local/db/AppDatabase.kt`

```kotlin
@Database(
    entities = [
        UserProfileEntity::class,
        RouteEntity::class,
        RouteDeletionEntity::class,
        WaypointEntity::class,
        WeatherForecastEntity::class
    ],
    version = 9,
    exportSchema = false
)
@TypeConverters(GeoPointListConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun routeDao(): RouteDao
    abstract fun routeDeletionDao(): RouteDeletionDao
    abstract fun waypointDao(): WaypointDao
    abstract fun weatherForecastDao(): WeatherForecastDao
}
```

Пояснение:

- `RouteEntity` хранит маршрут;
- `WaypointEntity` хранит остановки, привязанные к точкам маршрута;
- `WeatherForecastEntity` хранит последний полученный прогноз, включая диапазон стоянки;
- `RouteDeletionEntity` хранит pending-delete события для backend sync;
- `GeoPointListConverter` нужен, потому что Room не умеет хранить `List<GeoPoint>` напрямую.

Пример миграции tombstone-таблицы:

```kotlin
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS route_deletions (
                clientRouteId TEXT NOT NULL,
                userId TEXT NOT NULL,
                remoteRouteId TEXT NOT NULL,
                baseUpdatedAt INTEGER NOT NULL,
                deletedAt INTEGER NOT NULL,
                PRIMARY KEY(clientRouteId)
            )
            """.trimIndent()
        )
    }
}
```

Пояснение:

- migration добавляет таблицу tombstones;
- tombstone нужен, чтобы локальное удаление не потерялось до следующей sync;
- без этой таблицы backend не узнал бы, что пользователь удалил маршрут offline.

### 6. Защищенное хранение сессии

Access token нельзя хранить в обычных preferences. Для этого используется `EncryptedSharedPreferences`.

Файл: `data/auth/SecureSessionStore.kt`

```kotlin
class SecureSessionStore(context: Context) : AuthSessionStore {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_session_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
```

Сохранение активной сессии:

```kotlin
override suspend fun saveActiveSession(user: UserProfile, token: String) {
    sharedPreferences.edit(commit = true) {
        putString("user_id", user.id)
        putString("user_email", user.email)
        putString("auth_token", token)
    }
}
```

Пояснение:

- token нужен OkHttp interceptor для backend-запросов;
- `commit = true` гарантирует запись до продолжения сценария;
- user id/email сохраняются рядом, чтобы восстановить сессию после перезапуска.

### 7. Backend API и token interceptor

Retrofit API создается централизованно. Auth token добавляется в каждый запрос, если он есть.

Файл: `data/remote/BackendApiFactory.kt`

```kotlin
private fun createHttpClient(): OkHttpClient {
    val builder = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val token = sessionStore.getToken()
            val request = if (token.isNullOrBlank()) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            chain.proceed(request)
        }

    if (BuildConfig.DEBUG) {
        builder.addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
    }

    return builder.build()
}
```

Пояснение:

- ViewModel не знает про token;
- repository не дублируют auth header;
- debug logging помогает видеть `/api/auth/me`, `/api/sync/routes`, `/api/forecast/by-waypoints`;
- timeouts защищают UI от бесконечного ожидания backend.

### 8. Валидация координат без дублей

Ввод координат используется в редактировании маршрута и точки. Чтобы не копировать одну и ту же проверку в разные ViewModel, создан общий parser.

Файл: `domain/validation/CoordinateInputParser.kt`

```kotlin
object CoordinateInputParser {

    fun geoPoint(
        latitudeRaw: String,
        longitudeRaw: String
    ): GeoPointValidationResult {
        val latitude = coordinate(
            raw = latitudeRaw,
            range = -90.0..90.0,
            numberError = "Введите число от -90 до 90",
            rangeError = "Широта должна быть в диапазоне -90..90"
        )
        val longitude = coordinate(
            raw = longitudeRaw,
            range = -180.0..180.0,
            numberError = "Введите число от -180 до 180",
            rangeError = "Долгота должна быть в диапазоне -180..180"
        )
        return GeoPointValidationResult(
            point = latitude.value?.let { lat ->
                longitude.value?.let { lon -> GeoPoint(lat, lon) }
            },
            latitudeError = latitude.error,
            longitudeError = longitude.error
        )
    }
}
```

Использование во ViewModel:

```kotlin
val pointResult = CoordinateInputParser.geoPoint(
    latitudeRaw = state.latitudeText,
    longitudeRaw = state.longitudeText
)
val point = pointResult.point
if (point == null) {
    _uiState.value = state.copy(
        latitudeError = pointResult.latitudeError,
        longitudeError = pointResult.longitudeError,
        errorMessage = null
    )
    return
}
```

Пояснение:

- одна реализация правил для широты и долготы;
- нет `!!` после проверки;
- ViewModel занимается сценарием, а не низкоуровневым парсингом.

### 9. Расчет длины маршрута

Длина маршрута считается в domain-слое, а не в UI. Это дает возможность тестировать расчет отдельно.

Файл: `domain/route/RouteDistanceCalculator.kt`

```kotlin
object RouteDistanceCalculator {
    private const val EARTH_RADIUS_KM = 6371.0

    fun calculateTotalDistanceKm(points: List<GeoPoint>): Double {
        if (points.size < 2) return 0.0

        var distance = 0.0
        for (index in 0 until points.lastIndex) {
            distance += haversineKm(points[index], points[index + 1])
        }
        return distance
    }
}
```

Пояснение:

- если точек меньше двух, длина равна нулю;
- цикл проходит по соседним точкам маршрута;
- каждый соседний отрезок считается по формуле haversine;
- сумма отрезков дает общую длину маршрута;
- экран получает уже готовое число.

Пример миграции для диапазонов стоянки и прогноза:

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
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN precipitationProbabilityMaxPct INTEGER")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN precipitationIntensityMaxMmH REAL")
        db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN coverageWarning TEXT")
    }
}
```

Пояснение:

- `estimatedDepartureTime` отличает обычную точку прохождения от стоянки с диапазоном;
- `forecastWindowStart/End` позволяют показать усредненный прогноз за стоянку;
- `worstForecastTime` показывает, когда внутри диапазона ожидается худшее условие;
- min/max поля нужны UI, чтобы показать "температура от X до Y" и "ветер от X до Y";
- `coverageWarning` показывает, что backend не смог покрыть весь выбранный диапазон.

### 10. Точки маршрута и остановки

Ранее интерфейс разделял "опорные точки" маршрута и "ключевые точки". Это было неочевидно: пользователь видел линию маршрута отдельно и остановки отдельно. Сейчас основной сценарий проще:

1. Пользователь редактирует только точки маршрута.
2. Любую точку маршрута можно отметить галочкой "Остановка для прогноза".
3. Для остановки можно выбрать дату/время прохождения.
4. Если человек остается на стоянке, он вводит длительность в часах.
5. При сохранении ViewModel синхронизирует остановки с таблицей `waypoints`.

Файл: `model/Waypoint.kt`

```kotlin
data class Waypoint(
    val id: String,
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: Long? = null,
    val estimatedDepartureTime: Long? = null,
    val orderIndex: Int
)
```

Пояснение:

- `Waypoint` теперь фактически означает остановку маршрута;
- координаты остановки берутся из точки маршрута;
- `estimatedArrivalTime` - время прохождения/начала стоянки;
- `estimatedDepartureTime` - конец стоянки, если пользователь ввел длительность;
- если `estimatedDepartureTime == null`, прогноз строится на одну временную координату.

Файл: `feature/route/edit/RouteEditViewModel.kt`

```kotlin
fun onStopPointToggle(index: Int, isStop: Boolean) {
    val state = _uiState.value
    if (index !in state.geometryPoints.indices) return
    val nextStops = if (isStop) {
        state.stopPointIndexes + index
    } else {
        state.stopPointIndexes - index
    }

    _uiState.value = state.copy(
        stopPointIndexes = nextStops,
        stopArrivalTimes = if (isStop) state.stopArrivalTimes else state.stopArrivalTimes - index,
        stopDurationHourTexts = if (isStop) {
            state.stopDurationHourTexts + (index to state.stopDurationHourTexts[index].orEmpty())
        } else {
            state.stopDurationHourTexts - index
        }
    )
}
```

Пояснение:

- остановка хранится не отдельной произвольной координатой, а индексом точки маршрута;
- при снятии галочки очищаются время и длительность этой остановки;
- так нельзя случайно создать остановку, не лежащую на маршруте.

При сохранении остановки сопоставляются с точками линии маршрута:

```kotlin
private suspend fun syncStopWaypoints(
    routeId: String,
    oldGeometry: List<GeoPoint>,
    newGeometry: List<GeoPoint>,
    stopPointIndexes: Set<Int>,
    timesByIndex: Map<Int, StopTimes>,
    existingWaypoints: List<Waypoint>
): Set<Int> {
    val validStopIndexes = stopPointIndexes
        .filter { index -> index in newGeometry.indices }
        .sorted()
    val existingByOldPointIndex = existingWaypoints.byNearestRoutePoint(oldGeometry.ifEmpty { newGeometry })
    val existingByNewPointIndex = existingWaypoints.byNearestRoutePoint(newGeometry)
    val savedIds = mutableSetOf<String>()

    validStopIndexes.forEachIndexed { stopOrder, routePointIndex ->
        val point = newGeometry[routePointIndex]
        val existing = listOfNotNull(
            existingByNewPointIndex[routePointIndex],
            existingByOldPointIndex[routePointIndex]
        ).firstOrNull()
        val stopTimes = timesByIndex[routePointIndex]
        val waypoint = existing?.copy(
            latitude = point.latitude,
            longitude = point.longitude,
            estimatedArrivalTime = stopTimes?.arrivalTime,
            estimatedDepartureTime = stopTimes?.departureTime,
            orderIndex = stopOrder
        ) ?: Waypoint(...)

        val saved = waypointsRepository.upsertWaypoint(waypoint)
        savedIds += saved.id
    }

    existingWaypoints
        .filterNot { waypoint -> waypoint.id in savedIds }
        .forEach { waypoint -> waypointsRepository.deleteWaypoint(routeId, waypoint.id) }
}
```

Пояснение:

- при редактировании геометрии старые остановки не теряются;
- существующая остановка ищется по ближайшей старой/новой точке маршрута;
- лишние остановки удаляются, если пользователь снял галочку или удалил точку маршрута;
- `orderIndex` остановок нормализуется по порядку маршрута.

### 11. Выбор даты, времени и длительности стоянки

Для времени прохождения используется двухшаговый выбор: сначала `DatePicker`, потом нативный Android `TimePicker`. Это удобнее ручного ввода и уменьшает ошибки формата.

Файл: `feature/route/edit/RouteEditScreen.kt`

```kotlin
if (showArrivalDialog) {
    StopArrivalDateDialog(
        initialTime = arrivalTime,
        onDismiss = { showArrivalDialog = false },
        onConfirm = { dateMillis ->
            selectedDateMillis = dateMillis
            showArrivalDialog = false
            showArrivalTimeDialog = true
        }
    )
}
```

Нативный выбор времени:

```kotlin
AndroidView(
    factory = { context ->
        TimePicker(
            ContextThemeWrapper(
                context,
                R.style.WidgetMyApplicationSpinnerTimePicker
            )
        ).apply {
            setIs24HourView(true)
            hour = selectedHour
            minute = selectedMinute
            setOnTimeChangedListener { _, hourOfDay, selected ->
                selectedHour = hourOfDay
                selectedMinute = selected
            }
        }
    }
)
```

Пояснение:

- дата выбирается календарем Material 3;
- время выбирается системным Android-компонентом;
- стиль `WidgetMyApplicationSpinnerTimePicker` просит spinner-режим, где он поддерживается системой;
- длительность стоянки вводится отдельной кнопкой в часах: `8`, `2.5`, `1,5`.

### 12. Прогноз на точку и на диапазон

Если у остановки заполнено только `estimatedArrivalTime`, клиент просит прогноз на одну временную координату. Если заполнены `estimatedArrivalTime` и `estimatedDepartureTime`, backend возвращает прогноз по диапазону стоянки.

Файл: `data/remote/BackendMappers.kt`

```kotlin
fun List<Waypoint>.toForecastRequestDto(now: Long = System.currentTimeMillis()): ForecastByWaypointsRequestDto {
    return ForecastByWaypointsRequestDto(
        waypoints = sortedBy { waypoint -> waypoint.orderIndex }
            .map { waypoint ->
                ForecastWaypointRequestDto(
                    clientWaypointId = waypoint.id,
                    latitude = waypoint.latitude,
                    longitude = waypoint.longitude,
                    pointName = waypoint.pointName,
                    estimatedArrivalTime = BackendTime.formatMillis(waypoint.estimatedArrivalTime ?: now),
                    estimatedDepartureTime = waypoint.estimatedDepartureTime?.let(BackendTime::formatMillis),
                    orderIndex = waypoint.orderIndex
                )
            }
    )
}
```

DTO прогноза поддерживает поля диапазона:

```kotlin
data class WeatherForecast(
    val forecastTime: Long,
    val forecastWindowStart: Long? = null,
    val forecastWindowEnd: Long? = null,
    val worstForecastTime: Long? = null,
    val temperatureMinC: Double? = null,
    val temperatureMaxC: Double? = null,
    val windSpeedMinMs: Double? = null,
    val windSpeedMaxMs: Double? = null,
    val coverageWarning: String? = null
)
```

Пояснение:

- UI может показать диапазон температуры и ветра;
- `worstForecastTime` нужен для отдельной карточки "проблема ожидается в это время";
- `coverageWarning` выводится пользователю, если backend не смог покрыть весь интервал.

### 13. Погодные индикаторы на карте

Главная карта показывает маршрут и остановки. Если прогноз благоприятный, маркер остается обычным. Если статус `ATTENTION` или `DANGEROUS`, marker icon получает визуальный погодный индикатор.

Файл: `feature/map/home/MapHomeScreen.kt`

```kotlin
val selectedMarkers = remember(selected.waypoints) {
    selected.waypoints.map { waypoint ->
        OsmRouteMarker(
            id = waypoint.id,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            title = waypoint.title,
            status = waypoint.status
        )
    }
}

OsmRouteMap(
    route = selected.route,
    markers = selectedMarkers,
    focusedMarkerId = uiState.focusedWaypointId,
    onMarkerClick = { waypointId ->
        onOpenWaypointForecast(selected.route.id, waypointId)
    }
)
```

Пояснение:

- прогноз остановки открывается прямо с карты;
- карта не рисует лишний warning для благоприятного прогноза;
- статус берется из последнего сохраненного агрегированного прогноза.

### 14. Offline-first прогноз и fallback

Прогноз хранится локально. Если backend недоступен, приложение не должно очищать последний прогноз.

Файл: `data/weather/RoomWeatherRepository.kt`

```kotlin
private suspend fun refreshFromBackendIfAvailable(routeId: String): List<WaypointForecastBundle>? {
    val currentUser = authRepository?.currentUser?.value ?: return null
    if (GuestSession.isGuest(currentUser)) return null
    val dataSource = backendForecastDataSource ?: return null

    val waypoints = waypointDao.getWaypointsByRouteId(routeId)
        .sortedBy { waypoint -> waypoint.orderIndex }
        .map { waypoint -> waypoint.toDomain() }
    if (waypoints.isEmpty()) return emptyList()

    return runCatching {
        val remoteBundles = dataSource.requestForecastByWaypoints(waypoints)
        remoteBundles
            .filter { bundle -> bundle.hasForecastData() }
            .forEach { bundle -> persistBundle(bundle) }
        val bundlesByWaypointId = remoteBundles.associateBy { bundle -> bundle.waypointId }
        waypoints.map { waypoint ->
            val remoteBundle = bundlesByWaypointId[waypoint.id]
            when {
                remoteBundle == null -> loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Backend не вернул прогноз для точки. Показана последняя сохраненная версия."
                )

                remoteBundle.hasForecastData() -> remoteBundle

                else -> loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Backend вернул пустой прогноз для точки. Показана последняя сохраненная версия."
                )
            }
        }
    }.getOrElse {
        waypoints.map { waypoint ->
            loadStoredBundleOrFallback(
                waypointId = waypoint.id,
                message = "Не удалось обновить прогноз через backend. Показана последняя сохраненная версия."
            )
        }
    }
}
```

Пояснение:

- guest user не вызывает backend forecast;
- backend вызывается только для account user;
- удачный backend-ответ сохраняется в Room;
- при ошибке возвращается последний сохраненный прогноз;
- пользователь видит stale/message, но экран не ломается.

### 15. Partial-data прогноз

Backend может вернуть прогноз без части полей. Android не падает, а помечает forecast как неполный.

Файл: `data/remote/BackendMappers.kt`

```kotlin
private fun BackendWeatherForecastDto.missingRequiredFields(): List<String> {
    return buildList {
        if (temperatureC == null) add("temperatureC")
        if (windSpeedMs == null) add("windSpeedMs")
        if (windDirectionDeg == null) add("windDirectionDeg")
        if (precipitationProbabilityPct == null) add("precipitationProbabilityPct")
        if (pressureHpa == null) add("pressureHpa")
        if (status == null) add("status")
    }
}
```

Файл: `domain/weather/ForecastDataCompleteness.kt`

```kotlin
fun WaypointForecastBundle.hasPartialData(): Boolean {
    return aggregatedForecast?.hasPartialData() == true ||
        sourceForecasts.any(WeatherForecast::hasPartialData)
}
```

Пояснение:

- nullable weather fields - осознанная защита от неполного backend DTO;
- UI может показать предупреждение вместо crash;
- важная стабильность для интеграционного этапа.

### 16. Sync snapshot без прогнозов

Синхронизация переносит маршруты и остановки. Прогнозы не синхронизируются, потому что они быстро устаревают и пересчитываются по требованию.

Файл: `data/sync/BackendSyncRepository.kt`

```kotlin
private fun RouteBackupSnapshot.withoutForecasts(): RouteBackupSnapshot {
    return copy(
        routes = routes.map { routeItem ->
            RouteBackupRoute(
                route = routeItem.route,
                waypoints = routeItem.waypoints.map { waypointItem ->
                    RouteBackupWaypoint(
                        waypoint = waypointItem.waypoint,
                        forecasts = emptyList()
                    )
                }
            )
        }
    )
}
```

Пояснение:

- local backup хранит forecast;
- backend sync forecast не хранит;
- это уменьшает payload и исключает перенос устаревшей погоды между устройствами.

### 17. Выбор sync-действия

Перед sync приложение сравнивает локальный и удаленный snapshot summary.

Файл: `data/sync/BackendSyncRepository.kt`

```kotlin
val action = if (pendingDeletes.isNotEmpty()) {
    SyncAction.UPLOAD
} else {
    SyncPlanResolver.resolve(local = localSummary, remote = remoteSummary)
}
```

Пояснение:

- pending deletes имеют приоритет, иначе удаление может потеряться;
- если удалений нет, решение принимает `SyncPlanResolver`;
- для учебного проекта конфликтный merge UI не реализован, конфликт показывается сообщением.

### 18. Backup import и сохранение порядка точек

При импорте backup точки сортируются по `orderIndex`, затем индексы нормализуются. Это защищает UI от поврежденного или старого JSON.

Файл: `data/backup/RouteSnapshotStore.kt`

```kotlin
val sortedWaypointItems = routeItem.waypoints
    .sortedBy { item -> item.waypoint.orderIndex }
val normalizedWaypoints = sortedWaypointItems
    .mapIndexed { index, item ->
        item.waypoint.copy(
            routeId = routeId,
            orderIndex = index
        )
    }
waypointDao.upsertAll(normalizedWaypoints.map { waypoint -> waypoint.toEntity() })
```

Пояснение:

- импорт не доверяет порядку элементов в JSON;
- после импорта порядок всегда становится `0, 1, 2...`;
- forecast сохраняется после нормализации, чтобы не привязаться к неправильной точке.

### 19. BuildConfig для backend URL

Debug-сборка использует emulator alias `10.0.2.2`. Release-сборка получает URL через Gradle property.

Файл: `app/build.gradle.kts`

```kotlin
buildTypes {
    debug {
        buildConfigField(
            "String",
            "BACKEND_BASE_URL",
            "http://10.0.2.2:8080/".toBuildConfigString()
        )
    }
    release {
        buildConfigField(
            "String",
            "BACKEND_BASE_URL",
            releaseBackendBaseUrl.toBuildConfigString()
        )
        isMinifyEnabled = true
        isShrinkResources = true
    }
}
```

Пояснение:

- debug работает с backend в Docker/WSL на host machine;
- release не зашивает локальный адрес;
- minify/shrink уменьшают размер release APK.

## Главные пользовательские потоки

### Запуск

1. `RoutePlannerApplication` инициализирует `AppContainer`.
2. `MainActivity` включает edge-to-edge и открывает `RoutePlannerApp`.
3. `RoutePlannerApp` стартует с `splash`.
4. `SplashViewModel` проверяет активную сессию через `AuthRepository`.
5. Если сессия есть - переход на главную карту.
6. Если сессии нет - переход на login.

### Авторизация

1. Login/register экран передает email/password во ViewModel.
2. `BackendAuthRepository` вызывает `AuthApi`.
3. Backend возвращает пользователя и token.
4. Пользователь сохраняется в `UserProfilesRepository`.
5. Token и активная сессия сохраняются в `SecureSessionStore`.
6. `currentUser` обновляется через `StateFlow`.

Guest mode создает локальный профиль через `GuestSession` и не требует backend.

### Главная карта

1. `MapHomeViewModel` грузит список маршрутов и выбранный маршрут.
2. Геометрия маршрута и точки передаются в `MapHomeUiState`.
3. `MapHomeScreen` показывает `OsmRouteMap`.
4. При возврате с экранов редактирования Navigation кладет route id в `savedStateHandle`.
5. `OnResumeEffect` на главной карте читает этот result и делает reload только когда были правки.

Это снижает оверхед: карта не пересоздается при каждом безусловном back.

### Редактирование маршрута

1. `RouteEditViewModel` грузит маршрут по `routeId`.
2. Пользователь меняет имя, тип, геометрию.
3. Координаты парсятся через `CoordinateInputParser`.
4. Длина считается через `RouteDistanceCalculator`.
5. `RoutesRepository` сохраняет маршрут в Room.
6. ViewModel помечает, что главная карта должна обновиться при back.

### Точки маршрута и остановки

1. Основной сценарий редактирования находится в `RouteEditViewModel`.
2. Пользователь добавляет точки маршрута на карте или вручную по координатам.
3. Любую точку маршрута можно отметить как остановку.
4. Для остановки можно выбрать дату/время прохождения и длительность стоянки.
5. При сохранении остановки сохраняются в `waypoints`, а лишние старые остановки удаляются.
6. `WaypointsListViewModel` остается экраном просмотра/фокуса остановок и перехода к прогнозу.

### Прогноз

1. `RouteForecastViewModel` запрашивает прогноз через `RefreshRouteForecastUseCase`.
2. Use case идет в `WeatherRepository`.
3. `RoomWeatherRepository` выбирает режим:
   - account user + backend доступен - запрос в backend forecast endpoint;
   - guest/fallback/demo - mock forecast contract.
4. Полученный прогноз сохраняется в Room.
5. `RouteWeatherSummaryBuilder` строит итоговую сводку по маршруту.
6. `WeatherDetailsViewModel` показывает детализацию по конкретной точке.
7. Если у остановки есть `estimatedDepartureTime`, backend строит прогноз по диапазону стоянки.

Backend может вернуть неполные погодные поля. Это не считается crash-ситуацией: `WeatherForecast` допускает nullable-поля, а UI показывает partial-data сообщение.

### Синхронизация

1. `AccountViewModel` вызывает `SyncRepository`.
2. `BackendSyncRepository` строит локальный snapshot через `RouteSnapshotStore`.
3. Прогнозы из sync исключаются: backend strategy - `recalculate-on-demand`.
4. `SyncPlanResolver` выбирает действие: upload, download или no changes.
5. Upload отправляет маршруты и pending deletes.
6. Download применяет remote routes и remote deletions в Room.
7. После успешной sync обновляется `lastSyncTimestamp`.

Удаления маршрутов хранятся через tombstone-таблицу `route_deletions`, чтобы backend мог узнать о локальном удалении.

### Backup

1. `LocalRouteBackupRepository` экспортирует snapshot в JSON.
2. `RouteBackupJsonCodec` кодирует/декодирует формат.
3. `RouteSnapshotStore` строит snapshot из Room и импортирует его обратно.
4. Import нормализует `orderIndex` точек и сохраняет forecast к правильным waypoint.

Backup локальный. Это не то же самое, что backend sync.

## Структура проекта

```text
app/src/main/java/com/example/myapplication/
  MainActivity.kt
  RoutePlannerApplication.kt
  core/
  data/
  domain/
  feature/
  model/
  navigation/
  ui/

app/src/test/
  unit-тесты ViewModel, domain, mappers, repository-логики

app/src/androidTest/
  instrumented-тесты Room, миграций и offline-first сценариев
```

## Точки входа

| Файл | Роль |
| --- | --- |
| `RoutePlannerApplication.kt` | `Application`. Включает debug logging и инициализирует `AppContainer`. |
| `MainActivity.kt` | Единственная Activity. Настраивает edge-to-edge, Compose theme и запускает `RoutePlannerApp`. |
| `core/di/AppContainer.kt` | Ручной service locator. Создает database, repositories, API, use case. |
| `navigation/AppNavHost.kt` | Главный NavHost приложения. Связывает экраны, ViewModel и callbacks. |
| `navigation/AppDestinations.kt` | Все route constants и helper-функции для Navigation Compose. |

## Model layer

| Файл | Роль |
| --- | --- |
| `model/Route.kt` | `Route`, `GeoPoint`, `RouteType`. Основная модель маршрута, геометрии и типа маршрута. |
| `model/Waypoint.kt` | Остановка маршрута: координаты из точки маршрута, имя, время прохождения, конец стоянки, порядок. |
| `model/WeatherForecast.kt` | Погодный прогноз по остановке. Поддерживает nullable weather fields, partial-data, window forecast и warning покрытия диапазона. |
| `model/WaypointForecastBundle.kt` | Набор прогнозов по остановке: source forecasts, aggregated forecast, stale/message flags. |
| `model/UserProfile.kt` | Профиль пользователя и timestamp последней sync. |

## Core layer

| Файл | Роль |
| --- | --- |
| `core/di/AppContainer.kt` | Собирает зависимости. Использует lazy-инициализацию, чтобы тяжелые объекты создавались только по требованию. |
| `core/util/Logger.kt` | Тонкая обертка над логированием. Включается через `BuildConfig.DEBUG`. |

## Data layer: auth

| Файл | Роль |
| --- | --- |
| `data/auth/AuthRepository.kt` | Контракт авторизации: текущий пользователь, login/register/guest/logout. |
| `data/auth/BackendAuthRepository.kt` | Реализация через backend `AuthApi`, secure token store и локальный профиль. |
| `data/auth/AuthSessionStore.kt` | Контракт хранилища активной сессии. |
| `data/auth/SecureSessionStore.kt` | `EncryptedSharedPreferences` для user id, email, token, last sync timestamp. |
| `data/auth/GuestSession.kt` | Константы и helper для гостевого профиля. |
| `data/auth/FakeAuthRepository.kt` | Fake auth для тестов и локальных сценариев. |
| `data/auth/MockAccountStore.kt` | Контракт тестового account store. |
| `data/auth/SecureMockAccountStore.kt` | Secure storage для mock account данных. |

## Data layer: Room

| Файл | Роль |
| --- | --- |
| `data/local/db/AppDatabase.kt` | Room database. Версия 9. Содержит migrations 1-9. |
| `data/local/db/entity/RouteEntity.kt` | Таблица `routes`. Хранит route fields, geometry, remote metadata. |
| `data/local/db/entity/WaypointEntity.kt` | Таблица `waypoints`. Хранит остановки route id + arrival/departure time. |
| `data/local/db/entity/WeatherForecastEntity.kt` | Таблица `weather_forecasts`. Хранит source/aggregated forecast, ranges, worst time, coverage warning. |
| `data/local/db/entity/UserProfileEntity.kt` | Таблица `user_profiles`. Локальная копия профиля. |
| `data/local/db/entity/RouteDeletionEntity.kt` | Таблица `route_deletions`. Tombstones для sync удалений. |
| `data/local/db/dao/RouteDao.kt` | SQL для маршрутов. |
| `data/local/db/dao/WaypointDao.kt` | SQL для остановок маршрута. |
| `data/local/db/dao/WeatherForecastDao.kt` | SQL для прогнозов. |
| `data/local/db/dao/UserProfileDao.kt` | SQL для профилей. |
| `data/local/db/dao/RouteDeletionDao.kt` | SQL для tombstones удаленных маршрутов. |
| `data/local/db/converter/GeoPointListConverter.kt` | TypeConverter для списка `GeoPoint` в geometry маршрута. |
| `data/local/db/mapper/DomainMappers.kt` | Маппинг entity <-> domain model. |
| `data/local/seed/DemoSeedInitializer.kt` | Создает demo маршруты только после включения примеров кнопкой/настройкой. |

## Data layer: routes and waypoints

| Файл | Роль |
| --- | --- |
| `data/routes/RoutesRepository.kt` | Контракт CRUD маршрутов. |
| `data/routes/RoomRoutesRepository.kt` | Реализация через Room. Также вызывает demo seed при необходимости. |
| `data/routes/FakeRoutesRepository.kt` | Fake routes для unit-тестов. |
| `data/waypoints/WaypointsRepository.kt` | Контракт CRUD остановок маршрута. |
| `data/waypoints/RoomWaypointsRepository.kt` | Реализация через Room. Управляет order index, arrival/departure time и связью с route. |
| `data/waypoints/FakeWaypointsRepository.kt` | Fake stops/waypoints для unit-тестов. |

## Data layer: settings

| Файл | Роль |
| --- | --- |
| `data/settings/AppSettings.kt` | Модель настроек: demo data, imperial units, mock forecast mode. |
| `data/settings/SettingsRepository.kt` | Контракт настроек. |
| `data/settings/DataStoreSettingsRepository.kt` | Реализация через DataStore Preferences. |

## Data layer: remote/backend

| Файл | Роль |
| --- | --- |
| `data/remote/BackendApiFactory.kt` | Создает Retrofit/OkHttp API. Добавляет auth token в запросы. |
| `data/remote/BackendTime.kt` | Парсинг и форматирование backend timestamps. |
| `data/remote/BackendGeometryMapper.kt` | Кодирование/декодирование geometry между Android и backend JSON. |
| `data/remote/BackendMappers.kt` | Маппинг backend DTO в domain model и request DTO. |
| `data/remote/api/AuthApi.kt` | Retrofit endpoints для auth. |
| `data/remote/api/RouteApi.kt` | Retrofit endpoints для routes. |
| `data/remote/api/ForecastApi.kt` | Retrofit endpoints для forecast. |
| `data/remote/api/SyncApi.kt` | Retrofit endpoints для sync. |
| `data/remote/dto/AuthDtos.kt` | DTO auth requests/responses. |
| `data/remote/dto/RouteDtos.kt` | DTO routes/waypoints. |
| `data/remote/dto/ForecastDtos.kt` | DTO forecast response/request. |
| `data/remote/dto/SyncDtos.kt` | DTO sync requests/responses. |

## Data layer: weather

| Файл | Роль |
| --- | --- |
| `data/weather/WeatherRepository.kt` | Контракт получения и обновления прогнозов. |
| `data/weather/RoomWeatherRepository.kt` | Основная реализация. Читает/пишет Room, выбирает backend или mock источник. |
| `data/weather/remote/BackendForecastDataSource.kt` | Тонкий wrapper вокруг `ForecastApi`. |
| `data/weather/contract/WeatherForecastContract.kt` | Внутренний contract для mock/backend weather data shape. |
| `data/weather/mock/MockWeatherContractFactory.kt` | Генерация demo-прогнозов для одиночного времени и диапазона стоянки. |
| `data/mock/MockForecastMode.kt` | Режимы mock forecast: auto/error/empty и т.п. |
| `data/mock/MockScenarioCatalog.kt` | Каталог demo маршрутов и погодных сценариев. |

## Data layer: backup

| Файл | Роль |
| --- | --- |
| `data/backup/RouteBackupRepository.kt` | Контракт export/import backup. |
| `data/backup/LocalRouteBackupRepository.kt` | Реализация через локальные файлы и document picker flow. |
| `data/backup/RouteBackupModels.kt` | Snapshot-модели backup JSON. |
| `data/backup/RouteBackupJsonCodec.kt` | Ручное JSON кодирование/декодирование backup. |
| `data/backup/RouteSnapshotStore.kt` | Сборка snapshot из Room и импорт snapshot обратно в Room. |

## Data layer: sync

| Файл | Роль |
| --- | --- |
| `data/sync/SyncRepository.kt` | Контракт sync preview/sync all. |
| `data/sync/BackendSyncRepository.kt` | Sync через backend `/api/sync/routes`. |
| `data/sync/FakeSyncRepository.kt` | Fake sync для тестов. |
| `data/sync/SyncPlanResolver.kt` | Решает, нужен upload/download/no changes. |
| `data/sync/BackendSyncMappers.kt` | Маппинг local snapshot в sync request DTO. |
| `data/sync/BackendSyncErrorMessages.kt` | Человеческие сообщения для sync конфликтов/ошибок. |
| `data/userprofile/UserProfilesRepository.kt` | Контракт локальных профилей. |
| `data/userprofile/RoomUserProfilesRepository.kt` | Реализация профилей через Room. |

## Domain layer

| Файл | Роль |
| --- | --- |
| `domain/route/RouteDistanceCalculator.kt` | Расчет длины маршрута по списку `GeoPoint`. |
| `domain/validation/CoordinateInputParser.kt` | Единая валидация широты/долготы и сборка `GeoPoint`. |
| `domain/sync/RouteSyncPendingResolver.kt` | Проверяет, есть ли у route/snapshot изменения после last sync. |
| `domain/usecase/GetRoutesWithWaypointCountUseCase.kt` | Собирает маршруты с количеством остановок. |
| `domain/usecase/RouteWithWaypointCount.kt` | DTO для route list UI с количеством остановок. |
| `domain/usecase/GetRouteWeatherSummaryUseCase.kt` | Загружает прогнозы по маршруту и строит summary. |
| `domain/usecase/GetWaypointForecastBundleUseCase.kt` | Загружает forecast bundle по waypoint id. |
| `domain/usecase/RefreshRouteForecastUseCase.kt` | Обновляет прогноз маршрута. |
| `domain/weather/RouteWeatherSummary.kt` | Итоговая погодная сводка маршрута. |
| `domain/weather/RouteWeatherSummaryBuilder.kt` | Строит summary из forecast bundles. |
| `domain/weather/WeatherConditionEvaluator.kt` | Определяет статус погоды по числовым показателям. |
| `domain/weather/WeatherStatusExplainer.kt` | Формирует объяснение погодного статуса. |
| `domain/weather/ForecastDataCompleteness.kt` | Проверки partial-data для forecast/bundle. |
| `domain/weather/MockForecastTimeResolver.kt` | Выбирает forecast time для demo-прогноза по ETA. |

## Feature layer

В каждом feature-пакете обычно три файла:

- `*Screen.kt` - Compose UI;
- `*UiState.kt` - immutable состояние экрана;
- `*ViewModel.kt` - загрузка данных, обработка действий, сохранение, навигационные флаги.

### Auth

| Файл | Роль |
| --- | --- |
| `feature/auth/login/LoginScreen.kt` | UI логина. |
| `feature/auth/login/LoginUiState.kt` | Состояние формы login. |
| `feature/auth/login/LoginViewModel.kt` | Login, guest mode, переход после успеха. |
| `feature/auth/register/RegisterScreen.kt` | UI регистрации. |
| `feature/auth/register/RegisterUiState.kt` | Состояние формы register. |
| `feature/auth/register/RegisterViewModel.kt` | Register и переход после успеха. |

### Splash

| Файл | Роль |
| --- | --- |
| `feature/splash/SplashScreen.kt` | Экран проверки сессии. |
| `feature/splash/SplashUiState.kt` | Loading/error/navigation state splash. |
| `feature/splash/SplashViewModel.kt` | Проверяет `AuthRepository.hasActiveSession()`. |

### Main map

| Файл | Роль |
| --- | --- |
| `feature/map/home/MapHomeScreen.kt` | Главный экран с картой, панелью маршрутов и действиями. |
| `feature/map/home/MapHomeUiState.kt` | Состояние главной карты. |
| `feature/map/home/MapHomeViewModel.kt` | Загрузка маршрутов, выбор маршрута, создание нового маршрута, waypoint focus. |

### Routes list

| Файл | Роль |
| --- | --- |
| `feature/routes/RoutesListScreen.kt` | Dialog/fullscreen список маршрутов. |
| `feature/routes/RoutesUiState.kt` | Состояние списка маршрутов. |
| `feature/routes/RoutesListViewModel.kt` | Загрузка, создание и удаление маршрутов. |

### Route details/edit

| Файл | Роль |
| --- | --- |
| `feature/route/details/RouteDetailsScreen.kt` | Карточка маршрута: данные, прогноз, переходы. |
| `feature/route/details/RouteDetailsUiState.kt` | Состояние карточки маршрута. |
| `feature/route/details/RouteDetailsViewModel.kt` | Загрузка route details, request forecast, map refresh flag. |
| `feature/route/edit/RouteEditScreen.kt` | UI редактирования маршрута, геометрии, остановок, даты/времени и длительности стоянки. |
| `feature/route/edit/RouteEditUiState.kt` | Состояние формы маршрута, выбранной точки, stop indexes, arrival times и duration texts. |
| `feature/route/edit/RouteEditViewModel.kt` | CRUD геометрии, route validation, sync остановок с waypoints, save. |

### Stops / waypoints

| Файл | Роль |
| --- | --- |
| `feature/waypoints/list/WaypointsListScreen.kt` | Список остановок маршрута, карта контекста, фокус на остановке, переход к прогнозу. |
| `feature/waypoints/list/WaypointsListUiState.kt` | Состояние списка остановок. |
| `feature/waypoints/list/WaypointsListViewModel.kt` | Загрузка, delete, select/focus stop, weather navigation flag. |
| `feature/waypoints/edit/WaypointEditScreen.kt` | Дополнительная форма правки имени/ETA остановки. Основное создание остановок теперь идет из `RouteEditScreen`. |
| `feature/waypoints/edit/WaypointEditUiState.kt` | Состояние формы остановки. |
| `feature/waypoints/edit/WaypointEditViewModel.kt` | Валидация имени/ETA, save waypoint. |

### Weather

| Файл | Роль |
| --- | --- |
| `feature/weather/route/RouteForecastScreen.kt` | Прогноз по всем остановкам маршрута. |
| `feature/weather/route/RouteForecastUiState.kt` | Состояние route forecast screen. |
| `feature/weather/route/RouteForecastViewModel.kt` | Загрузка/обновление прогноза маршрута. |
| `feature/weather/details/WeatherDetailsScreen.kt` | Детализация прогноза одной остановки. |
| `feature/weather/details/WeatherDetailsUiState.kt` | Состояние weather details. |
| `feature/weather/details/WeatherDetailsViewModel.kt` | Загрузка forecast bundle одной остановки. |

### Account and settings

| Файл | Роль |
| --- | --- |
| `feature/account/AccountScreen.kt` | Профиль, sync, backup export/import, logout. |
| `feature/account/AccountUiState.kt` | Состояние аккаунта, backup, sync preview/result. |
| `feature/account/AccountViewModel.kt` | Профиль, sync flow, backup flow, logout. |
| `feature/settings/SettingsScreen.kt` | Настройки demo data, units, mock forecast, logout. |
| `feature/settings/SettingsUiState.kt` | Состояние настроек. |
| `feature/settings/SettingsViewModel.kt` | Чтение/сохранение DataStore settings. |

## UI layer

| Файл | Роль |
| --- | --- |
| `ui/components/AppUi.kt` | Общие Compose-компоненты: cards, buttons, info blocks, route summary UI. |
| `ui/components/OsmRouteMap.kt` | Read-only карта маршрута для main/details/list screens. |
| `ui/components/OsmEditorMap.kt` | Интерактивная карта редактирования: add point, drag, markers, focus. |
| `ui/components/OsmMapGestures.kt` | Настройки жестов osmdroid, чтобы карта не конфликтовала с Compose UI. |
| `ui/components/OsmMarkerStyling.kt` | Стилизация markers/route overlay. |
| `ui/format/UiFormatters.kt` | Форматирование координат, расстояний, времени, погоды. |
| `ui/theme/Color.kt` | Цвета темы. |
| `ui/theme/Theme.kt` | Compose Material theme. |
| `ui/theme/Type.kt` | Typography. |

## Navigation детали

Основные destinations:

- `splash`
- `login`
- `register`
- `map_home`
- `routes`
- `route_details/{routeId}`
- `route_edit/{routeId}`
- `waypoints/{routeId}`
- `waypoint_edit/{routeId}/{waypointId}`
- `route_forecast/{routeId}`
- `weather_details/{routeId}/{waypointId}`
- `settings`
- `account_stub`

`routes`, `settings`, `account_stub` открываются как `dialog` с `usePlatformDefaultWidth = false`, чтобы выглядеть как fullscreen overlay. Это снижает риск конфликтов с основной картой и сохраняет back stack понятным.

Для возврата на главную карту используется `savedStateHandle`:

- `MAP_HOME_SELECTED_ROUTE_RESULT` - какой маршрут выбрать на home;
- `MAP_HOME_FOCUSED_WAYPOINT_RESULT` - на какой waypoint сфокусировать карту.

Map home читает эти значения только на `ON_RESUME` и только если они реально есть. Это важная оптимизация после прошлых багов с белым экраном: карта не грузится заново без причины.

## Локальная база данных

Room database:

- имя файла: `route_planner.db`;
- версия: `9`;
- `exportSchema = false`;
- миграции: `1 -> 2`, `2 -> 3`, `3 -> 4`, `4 -> 5`, `5 -> 6`, `6 -> 7`, `7 -> 8`, `8 -> 9`.

Таблицы:

- `user_profiles` - локальные профили;
- `routes` - маршруты;
- `waypoints` - остановки маршрута;
- `weather_forecasts` - прогнозы;
- `route_deletions` - tombstones для sync удалений.

Связи:

- route -> waypoints: один ко многим;
- waypoint -> forecasts: один ко многим;
- forecast удаляется cascade при удалении остановки;
- route deletion хранит `clientRouteId`, `remoteRouteId`, timestamps.

## Backend integration

Debug base URL задан в `app/build.gradle.kts`:

```kotlin
debug {
    buildConfigField(
        "String",
        "BACKEND_BASE_URL",
        "http://10.0.2.2:8080/"
    )
}
```

Release base URL берется из Gradle property:

```bash
./gradlew assembleRelease -PBACKEND_BASE_URL=https://example.com/
```

Backend APIs:

- `AuthApi` - register/login/me;
- `ForecastApi` - forecast by waypoints;
- `SyncApi` - route sync and deletes;
- `RouteApi` - route endpoints, если нужны прямые route operations.

OkHttp добавляет bearer token из `AuthSessionStore`. Logging interceptor включен для debug-поведения через factory.

## Offline-first и fallback

Правила:

- Room - основной источник локального состояния;
- backend-ошибка прогноза не должна удалять последний удачный прогноз;
- guest mode не требует backend;
- account mode использует backend forecast, если есть активный не-гостевой пользователь;
- sync переносит маршруты и остановки, но не переносит прогнозы;
- прогнозы пересчитываются по требованию и кэшируются локально.

Почему прогнозы не sync-ятся:

- backend strategy сейчас `recalculate-on-demand`;
- прогноз быстро устаревает;
- локальный последний прогноз нужен только как fallback для UI.

## Принципы кода

### KISS

Проект не использует избыточную архитектуру:

- нет многомодульности;
- нет DI-фреймворка;
- нет отдельного domain entity layer поверх текущих моделей;
- нет сложного conflict merge UI;
- нет production-grade retry scheduler.

Это осознанно. Для учебного проекта важнее читаемость и стабильность.

### DRY

Повторяющаяся логика вынесена:

- парсинг координат - `CoordinateInputParser`;
- расчет расстояния - `RouteDistanceCalculator`;
- погодная summary logic - `RouteWeatherSummaryBuilder`;
- объяснение статусов - `WeatherStatusExplainer`;
- backend DTO mapping - `BackendMappers`;
- Room mapping - `DomainMappers`;
- UI formatting - `UiFormatters`.

### Производительность

Ключевые решения:

- тяжелые зависимости создаются lazy в `AppContainer`;
- карта не обновляется на каждый back, только если route реально менялся;
- `OsmEditorMap` и `OsmRouteMap` обновляют overlays через контролируемый `AndroidView` update;
- прогнозы и маршруты читаются из Room;
- sync snapshot не включает forecasts, чтобы не гонять устаревающие данные;
- release включает minify и shrink resources;
- Gradle configuration cache используется при сборке.

## Сборка

Полная локальная проверка:

```bash
./gradlew -Pkotlin.compiler.execution.strategy=in-process test assembleDebug assembleDebugAndroidTest assembleRelease
```

Быстрая debug-сборка:

```bash
./gradlew -Pkotlin.compiler.execution.strategy=in-process assembleDebug
```

Unit-тесты:

```bash
./gradlew -Pkotlin.compiler.execution.strategy=in-process test
```

Instrumented APK:

```bash
./gradlew -Pkotlin.compiler.execution.strategy=in-process assembleDebugAndroidTest
```

## Запуск с backend

В WSL из backend-проекта:

```bash
cd ../diplom2-back
docker compose up -d --build
docker compose ps
```

Проверка backend с Windows/WSL:

```bash
curl http://localhost:8080/api/health
```

Потом запустить Android-приложение из Android Studio. Emulator будет ходить на backend через:

```text
http://10.0.2.2:8080/
```

## Тесты

Unit-тесты лежат в `app/src/test`.

Покрытые области:

- auth repository;
- backend mappers;
- sync mappers;
- sync repository;
- sync plan resolver;
- route distance calculator;
- route sync pending resolver;
- route weather summary builder;
- weather condition evaluator;
- weather status explainer;
- mock forecast time resolver;
- backup JSON codec;
- mock catalog;
- room weather repository;
- backend forecast data source;
- ViewModel основных экранов;
- UI formatters.

Instrumented-тесты лежат в `app/src/androidTest`.

Покрытые области:

- Room migrations;
- offline-first Room сценарии;
- базовая instrumented проверка package context.

## Полный список тестовых файлов

| Файл | Что проверяет |
| --- | --- |
| `BackendAuthRepositoryTest.kt` | Login/register/session behavior backend auth repository. |
| `FakeAuthRepositoryTest.kt` | Fake auth behavior. |
| `RouteBackupJsonCodecTest.kt` | Backup JSON encode/decode, включая departure time и forecast window поля. |
| `MockScenarioCatalogTest.kt` | Demo scenarios. |
| `BackendMappersTest.kt` | Backend DTO <-> domain mapping, включая forecast ranges и coverage warning. |
| `BackendSyncErrorMessagesTest.kt` | Сообщения sync ошибок. |
| `BackendSyncMappersTest.kt` | Local snapshot -> sync DTO mapping, включая `estimatedDepartureTime`. |
| `BackendSyncRepositoryTest.kt` | Sync repository behavior. |
| `SyncPlanResolverTest.kt` | Upload/download/no changes decision. |
| `RoomWeatherRepositoryTest.kt` | Weather repository fallback/backend/mock logic. |
| `MockWeatherContractFactoryTest.kt` | Mock weather data generation for point/range scenarios. |
| `BackendForecastDataSourceTest.kt` | Forecast backend source, request arrival/departure mapping. |
| `RouteDistanceCalculatorTest.kt` | Расчет расстояния. |
| `RouteSyncPendingResolverTest.kt` | Pending sync timestamp logic. |
| `GetRoutesWithWaypointCountUseCaseTest.kt` | Route count use case. |
| `MockForecastTimeResolverTest.kt` | Demo forecast time logic. |
| `RouteWeatherSummaryBuilderTest.kt` | Weather summary building. |
| `WeatherConditionEvaluatorTest.kt` | Weather status evaluation. |
| `WeatherStatusExplainerTest.kt` | Human-readable weather explanations. |
| `AccountViewModelTest.kt` | Account screen state, sync, backup. |
| `MapHomeViewModelTest.kt` | Main map screen state. |
| `RouteEditViewModelTest.kt` | Route edit validation/save, stop checkbox, stop duration and departure time. |
| `RoutesListViewModelTest.kt` | Routes list CRUD. |
| `SplashViewModelTest.kt` | Session check navigation. |
| `WaypointEditViewModelTest.kt` | Waypoint edit validation/save. |
| `WaypointsListViewModelTest.kt` | Waypoint list behavior. |
| `WeatherDetailsViewModelTest.kt` | Forecast details loading. |
| `RouteForecastViewModelTest.kt` | Route forecast loading/refresh. |
| `UiFormattersTest.kt` | UI formatting helpers. |
| `MainDispatcherRule.kt` | Test rule for coroutine main dispatcher. |
| `AppDatabaseMigrationTest.kt` | Room migrations. |
| `OfflineFirstRoomTest.kt` | Offline-first Room behavior. |

## Как добавлять новую функцию

Типичный порядок:

1. Добавить или расширить model, если нужна новая сущность.
2. Если данные сохраняются - добавить entity/dao/migration.
3. Добавить метод в repository interface.
4. Реализовать метод в Room/backend/fake repository.
5. Если есть отдельная бизнес-логика - добавить use case/domain helper.
6. Добавить `UiState` поля.
7. Добавить действия во ViewModel.
8. Подключить callbacks в `AppNavHost`.
9. Обновить Screen.
10. Добавить unit-тест на domain/ViewModel/repository.

## Что важно не ломать

- Не пересоздавать карту без причины. Home map reload должен происходить только при изменениях.
- Не хранить остановки как произвольные координаты вне маршрута. Остановка должна быть привязана к точке маршрута.
- Не сбрасывать `estimatedDepartureTime` при редактировании геометрии маршрута.
- Не терять `forecastWindowStart/End`, `worstForecastTime` и `coverageWarning` при backup/sync mapping.
- Не удалять последний прогноз при ошибке backend.
- Не делать sync для guest user.
- Не сохранять token в обычные preferences.
- Не использовать `!!` в пользовательском вводе.
- Не дублировать парсинг координат в новых ViewModel.
- Не менять Room schema без migration.
- Не подменять local route id remote id без учета `remoteId`.
- Не добавлять тяжелую работу на main thread.

## Известные ограничения

- Account screen все еще совмещает профиль, sync и backup. Для production UX его лучше разделить.
- Sync conflict UI упрощен: конфликт показывается текстом, ручного merge экрана нет.
- Forecast history не вынесена в отдельный пользовательский сценарий.
- Backend forecast DTO допускает неполные поля, UI показывает partial-data.
- Release backend URL нужно задавать явно через `BACKEND_BASE_URL`.
- `exportSchema = false` подходит для учебного проекта, но для production лучше хранить Room schemas.

## Краткая приемка после изменений

Перед ручным тестированием:

```bash
./gradlew -Pkotlin.compiler.execution.strategy=in-process test assembleDebug
```

Минимальный ручной прогон:

1. Запуск без backend, вход гостем.
2. Создать маршрут, добавить геометрию, сохранить.
3. Добавить 3-5 точек маршрута и отметить часть из них как остановки.
4. Открыть маршрут на главной карте.
5. Быстро походить: account/settings/routes/back.
6. Обновить прогноз в guest mode.
7. Запустить backend, зарегистрироваться.
8. Проверить `/api/auth/me`, sync routes, backend forecast.
9. Экспортировать backup.
10. Импортировать backup.
11. Перезапустить приложение и проверить, что данные остались.

## План дальнейшей разработки

Подробный план лежит в [PLAN.md](PLAN.md).
