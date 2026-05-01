# Route Planner

Android-приложение для планирования туристических маршрутов, управления ключевыми точками и просмотра прогноза погоды по маршруту.

Проект учебный. Код специально держится проще production-уровня: ручной DI вместо Hilt, прямые repository-интерфейсы вместо сложной модульности, минимальный набор доменных use case. Цель - стабильная работа, понятная архитектура и возможность быстро защитить, доработать и протестировать проект.

## Статус проекта

Сейчас приложение умеет:

- запускаться в гостевом режиме и в режиме аккаунта;
- регистрировать и логинить пользователя через backend;
- хранить активную сессию и access token в `EncryptedSharedPreferences`;
- создавать, редактировать, удалять маршруты;
- редактировать геометрию маршрута вручную и через карту;
- считать длину маршрута;
- создавать, редактировать, удалять, переупорядочивать ключевые точки;
- выбирать координаты точки на карте;
- показывать главную карту с выбранным маршрутом и фокусом на ключевой точке;
- показывать прогноз по маршруту и по отдельной точке;
- получать прогноз через backend для account mode;
- использовать локальный demo-прогноз для guest/debug/fallback сценариев;
- сохранять маршруты, точки и последний прогноз в Room;
- экспортировать и импортировать локальный backup в JSON;
- синхронизировать маршруты и точки с backend через `/api/sync/routes`;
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

### Ключевые точки

1. `WaypointsListViewModel` грузит точки маршрута.
2. Можно выбрать точку, фокусировать ее на карте, менять порядок, удалять.
3. `WaypointEditViewModel` создает или редактирует точку.
4. Координаты также валидируются через `CoordinateInputParser`.
5. Сохранение точки помечает home map на обновление.

### Прогноз

1. `RouteForecastViewModel` запрашивает прогноз через `RefreshRouteForecastUseCase`.
2. Use case идет в `WeatherRepository`.
3. `RoomWeatherRepository` выбирает режим:
   - account user + backend доступен - запрос в backend forecast endpoint;
   - guest/debug/fallback - mock forecast contract.
4. Полученный прогноз сохраняется в Room.
5. `RouteWeatherSummaryBuilder` строит итоговую сводку по маршруту.
6. `WeatherDetailsViewModel` показывает детализацию по конкретной точке.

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
| `model/Waypoint.kt` | Ключевая точка маршрута: координаты, имя, ETA, порядок. |
| `model/WeatherForecast.kt` | Погодный прогноз по точке. Поддерживает nullable weather fields и partial-data состояние. |
| `model/WaypointForecastBundle.kt` | Набор прогнозов по точке: source forecasts, aggregated forecast, stale/message flags. |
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
| `data/local/db/AppDatabase.kt` | Room database. Версия 8. Содержит migrations 1-8. |
| `data/local/db/entity/RouteEntity.kt` | Таблица `routes`. Хранит route fields, geometry, remote metadata. |
| `data/local/db/entity/WaypointEntity.kt` | Таблица `waypoints`. Привязана к route id. |
| `data/local/db/entity/WeatherForecastEntity.kt` | Таблица `weather_forecasts`. Привязана к waypoint id, удаляется cascade. |
| `data/local/db/entity/UserProfileEntity.kt` | Таблица `user_profiles`. Локальная копия профиля. |
| `data/local/db/entity/RouteDeletionEntity.kt` | Таблица `route_deletions`. Tombstones для sync удалений. |
| `data/local/db/dao/RouteDao.kt` | SQL для маршрутов. |
| `data/local/db/dao/WaypointDao.kt` | SQL для ключевых точек. |
| `data/local/db/dao/WeatherForecastDao.kt` | SQL для прогнозов. |
| `data/local/db/dao/UserProfileDao.kt` | SQL для профилей. |
| `data/local/db/dao/RouteDeletionDao.kt` | SQL для tombstones удаленных маршрутов. |
| `data/local/db/converter/GeoPointListConverter.kt` | TypeConverter для списка `GeoPoint` в geometry маршрута. |
| `data/local/db/mapper/DomainMappers.kt` | Маппинг entity <-> domain model. |
| `data/local/seed/DemoSeedInitializer.kt` | Создает demo маршруты при первом запуске, если включен флаг demo data. |

## Data layer: routes and waypoints

| Файл | Роль |
| --- | --- |
| `data/routes/RoutesRepository.kt` | Контракт CRUD маршрутов. |
| `data/routes/RoomRoutesRepository.kt` | Реализация через Room. Также вызывает demo seed при необходимости. |
| `data/routes/FakeRoutesRepository.kt` | Fake routes для unit-тестов. |
| `data/waypoints/WaypointsRepository.kt` | Контракт CRUD ключевых точек. |
| `data/waypoints/RoomWaypointsRepository.kt` | Реализация через Room. Управляет order index и связью с route. |
| `data/waypoints/FakeWaypointsRepository.kt` | Fake waypoints для unit-тестов. |

## Data layer: settings

| Файл | Роль |
| --- | --- |
| `data/settings/AppSettings.kt` | Модель настроек: первый запуск, demo data, imperial units, mock forecast mode. |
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
| `data/weather/mock/MockWeatherContractFactory.kt` | Генерация demo-прогнозов для разных сценариев. |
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
| `domain/usecase/GetRoutesWithWaypointCountUseCase.kt` | Собирает маршруты с количеством точек. |
| `domain/usecase/RouteWithWaypointCount.kt` | DTO для route list UI. |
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
| `feature/route/edit/RouteEditScreen.kt` | UI редактирования маршрута и геометрии. |
| `feature/route/edit/RouteEditUiState.kt` | Состояние формы маршрута. |
| `feature/route/edit/RouteEditViewModel.kt` | CRUD геометрии, route validation, save. |

### Waypoints

| Файл | Роль |
| --- | --- |
| `feature/waypoints/list/WaypointsListScreen.kt` | Список точек маршрута и карта контекста. |
| `feature/waypoints/list/WaypointsListUiState.kt` | Состояние списка точек. |
| `feature/waypoints/list/WaypointsListViewModel.kt` | Загрузка, delete, reorder, select/focus waypoint. |
| `feature/waypoints/edit/WaypointEditScreen.kt` | Форма создания/редактирования точки и выбор координат на карте. |
| `feature/waypoints/edit/WaypointEditUiState.kt` | Состояние формы точки. |
| `feature/waypoints/edit/WaypointEditViewModel.kt` | Валидация, ETA, save waypoint. |

### Weather

| Файл | Роль |
| --- | --- |
| `feature/weather/route/RouteForecastScreen.kt` | Прогноз по всем точкам маршрута. |
| `feature/weather/route/RouteForecastUiState.kt` | Состояние route forecast screen. |
| `feature/weather/route/RouteForecastViewModel.kt` | Загрузка/обновление прогноза маршрута. |
| `feature/weather/details/WeatherDetailsScreen.kt` | Детализация прогноза одной точки. |
| `feature/weather/details/WeatherDetailsUiState.kt` | Состояние weather details. |
| `feature/weather/details/WeatherDetailsViewModel.kt` | Загрузка forecast bundle одной точки. |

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
- версия: `8`;
- `exportSchema = false`;
- миграции: `1 -> 2`, `2 -> 3`, `3 -> 4`, `4 -> 5`, `5 -> 6`, `6 -> 7`, `7 -> 8`.

Таблицы:

- `user_profiles` - локальные профили;
- `routes` - маршруты;
- `waypoints` - ключевые точки;
- `weather_forecasts` - прогнозы;
- `route_deletions` - tombstones для sync удалений.

Связи:

- route -> waypoints: один ко многим;
- waypoint -> forecasts: один ко многим;
- forecast удаляется cascade при удалении waypoint;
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
- sync переносит маршруты и точки, но не переносит прогнозы;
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
| `RouteBackupJsonCodecTest.kt` | Backup JSON encode/decode. |
| `MockScenarioCatalogTest.kt` | Demo scenarios. |
| `BackendMappersTest.kt` | Backend DTO <-> domain mapping. |
| `BackendSyncErrorMessagesTest.kt` | Сообщения sync ошибок. |
| `BackendSyncMappersTest.kt` | Local snapshot -> sync DTO mapping. |
| `BackendSyncRepositoryTest.kt` | Sync repository behavior. |
| `SyncPlanResolverTest.kt` | Upload/download/no changes decision. |
| `RoomWeatherRepositoryTest.kt` | Weather repository fallback/backend/mock logic. |
| `MockWeatherContractFactoryTest.kt` | Mock weather data generation. |
| `BackendForecastDataSourceTest.kt` | Forecast backend source. |
| `RouteDistanceCalculatorTest.kt` | Расчет расстояния. |
| `RouteSyncPendingResolverTest.kt` | Pending sync timestamp logic. |
| `GetRoutesWithWaypointCountUseCaseTest.kt` | Route count use case. |
| `MockForecastTimeResolverTest.kt` | Demo forecast time logic. |
| `RouteWeatherSummaryBuilderTest.kt` | Weather summary building. |
| `WeatherConditionEvaluatorTest.kt` | Weather status evaluation. |
| `WeatherStatusExplainerTest.kt` | Human-readable weather explanations. |
| `AccountViewModelTest.kt` | Account screen state, sync, backup. |
| `MapHomeViewModelTest.kt` | Main map screen state. |
| `RouteEditViewModelTest.kt` | Route edit validation/save. |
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
3. Добавить 3-5 ключевых точек.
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
