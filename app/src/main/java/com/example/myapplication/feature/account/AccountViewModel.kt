package com.example.myapplication.feature.account

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.backup.RouteBackupRepository
import com.example.myapplication.data.sync.SyncAction
import com.example.myapplication.data.sync.SyncRepository
import com.example.myapplication.data.sync.SyncResult
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.sync.RouteSyncPendingResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class AccountViewModel(
    private val authRepository: AuthRepository,
    private val routeBackupRepository: RouteBackupRepository,
    private val userProfilesRepository: UserProfilesRepository,
    private val getRoutesWithWaypointCountUseCase: GetRoutesWithWaypointCountUseCase,
    private val syncRepository: SyncRepository,
    private val weatherRepository: WeatherRepository
) : ViewModel() {

    constructor() : this(
        authRepository = AppContainer.authRepository,
        routeBackupRepository = AppContainer.routeBackupRepository,
        userProfilesRepository = AppContainer.userProfilesRepository,
        getRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
        syncRepository = AppContainer.syncRepository,
        weatherRepository = AppContainer.weatherRepository
    )

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        observeCurrentUser()
    }

    fun reload() {
        val currentUser = authRepository.currentUser.value ?: return
        loadAccountSnapshot(currentUser)
    }

    fun syncNow() {
        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { state ->
                    state.copy(errorMessage = "Активная сессия не найдена")
                }
                return
            }
        if (GuestSession.isGuest(currentUser)) {
            _uiState.update { state ->
                state.copy(errorMessage = "Гостевой режим не поддерживает sync. Войди в учетную запись.")
            }
            return
        }
        if (_uiState.value.isSyncing || _uiState.value.isLoggingOut) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isSyncing = true,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            syncRepository.syncAll().onSuccess {
                _uiState.update { state ->
                    state.copy(
                        isSyncing = false,
                        lastSyncTimestamp = it.completedAt,
                        pendingSyncCount = 0,
                        infoMessage = buildSyncMessage(it),
                        errorMessage = null
                    )
                }
                reload()
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isSyncing = false,
                        errorMessage = error.message ?: "Не удалось выполнить mock API sync"
                    )
                }
            }
        }
    }

    fun exportBackup() {
        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { state -> state.copy(errorMessage = "Активная сессия не найдена") }
                return
            }
        if (_uiState.value.isExportingBackup || _uiState.value.isImportingBackup || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isExportingBackup = true,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            runCatching {
                routeBackupRepository.exportBackup(currentUser.id)
            }.onSuccess { result ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        backupFilePath = result.filePath,
                        backupExportedAt = result.exportedAt,
                        backupRouteCount = result.routeCount,
                        backupWaypointCount = result.waypointCount,
                        backupForecastCount = result.forecastCount,
                        infoMessage = "Backup сохранен. Маршрутов: ${result.routeCount}, точек: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        errorMessage = error.message ?: "Не удалось сохранить backup"
                    )
                }
            }
        }
    }

    fun importBackup() {
        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { state -> state.copy(errorMessage = "Активная сессия не найдена") }
                return
            }
        if (_uiState.value.isImportingBackup || _uiState.value.isExportingBackup || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isImportingBackup = true,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            runCatching {
                routeBackupRepository.importLatestBackup(currentUser.id)
            }.onSuccess { result ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        backupFilePath = result.filePath,
                        backupExportedAt = result.exportedAt,
                        backupRouteCount = result.routeCount,
                        backupWaypointCount = result.waypointCount,
                        backupForecastCount = result.forecastCount,
                        infoMessage = "Backup импортирован. Маршрутов: ${result.routeCount}, точек: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
                reload()
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        errorMessage = error.message ?: "Не удалось импортировать backup"
                    )
                }
            }
        }
    }

    fun exportBackupToDocument(destinationUri: Uri) {
        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { state -> state.copy(errorMessage = "Активная сессия не найдена") }
                return
            }
        if (_uiState.value.isExportingBackup || _uiState.value.isImportingBackup || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isExportingBackup = true,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            runCatching {
                routeBackupRepository.exportBackupToUri(currentUser.id, destinationUri)
            }.onSuccess { result ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        backupFilePath = result.filePath,
                        backupExportedAt = result.exportedAt,
                        backupRouteCount = result.routeCount,
                        backupWaypointCount = result.waypointCount,
                        backupForecastCount = result.forecastCount,
                        infoMessage = "Backup сохранен в документ и локально. Маршрутов: ${result.routeCount}, точек: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        errorMessage = error.message ?: "Не удалось сохранить backup в документ"
                    )
                }
            }
        }
    }

    fun importBackupFromDocument(sourceUri: Uri) {
        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { state -> state.copy(errorMessage = "Активная сессия не найдена") }
                return
            }
        if (_uiState.value.isImportingBackup || _uiState.value.isExportingBackup || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isImportingBackup = true,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            runCatching {
                routeBackupRepository.importBackupFromUri(currentUser.id, sourceUri)
            }.onSuccess { result ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        backupFilePath = result.filePath,
                        backupExportedAt = result.exportedAt,
                        backupRouteCount = result.routeCount,
                        backupWaypointCount = result.waypointCount,
                        backupForecastCount = result.forecastCount,
                        infoMessage = "Backup импортирован из документа. Маршрутов: ${result.routeCount}, точек: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
                reload()
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        errorMessage = error.message ?: "Не удалось импортировать backup из документа"
                    )
                }
            }
        }
    }

    fun logout() {
        if (_uiState.value.isLoggingOut) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoggingOut = true,
                    infoMessage = null,
                    errorMessage = null,
                    logoutCompleted = false
                )
            }
            runCatching { authRepository.logout() }
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            isLoggingOut = false,
                            logoutCompleted = true
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoggingOut = false,
                            errorMessage = error.message ?: "Ошибка выхода из аккаунта"
                        )
                    }
                }
        }
    }

    fun onLogoutHandled() {
        _uiState.update { state -> state.copy(logoutCompleted = false) }
    }

    private fun observeCurrentUser() {
        viewModelScope.launch {
            authRepository.currentUser.collectLatest { user ->
                if (user == null) {
                    _uiState.value = AccountUiState(
                        isLoading = false,
                        isAuthorized = false,
                        isGuestMode = false,
                        isSyncing = false,
                        isExportingBackup = false,
                        isImportingBackup = false,
                        logoutCompleted = _uiState.value.logoutCompleted
                    )
                    return@collectLatest
                }

                loadAccountSnapshot(user)
            }
        }
    }

    private fun loadAccountSnapshot(user: com.example.myapplication.model.UserProfile) {
        _uiState.update { state ->
            state.copy(
                isLoading = true,
                isAuthorized = true,
                isGuestMode = GuestSession.isGuest(user),
                userId = user.id,
                email = GuestSession.displayEmail(user),
                lastSyncTimestamp = user.lastSyncTimestamp,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            runCatching {
                val persistedProfile = userProfilesRepository.getById(user.id)
                val routes = getRoutesWithWaypointCountUseCase(user.id)
                val backupInfo = runCatching {
                    routeBackupRepository.getLatestBackupInfo(user.id)
                }.getOrNull()
                val syncPreviewResult = syncRepository.getSyncPreview()
                val syncPreview = syncPreviewResult.getOrNull()
                val waypointCount = routes.sumOf { item -> item.waypointCount }
                val effectiveLastSync = persistedProfile?.lastSyncTimestamp ?: user.lastSyncTimestamp
                val pendingSyncCount = if (GuestSession.isGuest(user)) {
                    0
                } else {
                    calculatePendingSyncCount(
                        lastSyncTimestamp = effectiveLastSync,
                        routes = routes
                    )
                }
                AccountUiState(
                    isLoading = false,
                    isAuthorized = true,
                    isGuestMode = GuestSession.isGuest(user),
                    userId = user.id,
                    email = GuestSession.displayEmail(user),
                    lastSyncTimestamp = if (GuestSession.isGuest(user)) null else effectiveLastSync,
                    routeCount = routes.size,
                    waypointCount = waypointCount,
                    forecastCount = syncPreview?.localSummary?.forecastCount ?: 0,
                    pendingSyncCount = pendingSyncCount,
                    mockCloudRouteCount = syncPreview?.remoteSummary?.routeCount ?: 0,
                    mockCloudWaypointCount = syncPreview?.remoteSummary?.waypointCount ?: 0,
                    mockCloudForecastCount = syncPreview?.remoteSummary?.forecastCount ?: 0,
                    mockCloudLatestContentTimestamp = syncPreview?.remoteSummary?.latestContentTimestamp,
                    mockCloudFilePath = syncPreview?.remoteFilePath,
                    nextSyncAction = syncPreview?.suggestedAction?.takeIf { !GuestSession.isGuest(user) },
                    syncPreviewErrorMessage = if (GuestSession.isGuest(user)) {
                        null
                    } else {
                        syncPreviewResult.exceptionOrNull()?.message
                    },
                    backupFilePath = backupInfo?.filePath,
                    backupExportedAt = backupInfo?.exportedAt,
                    backupRouteCount = backupInfo?.routeCount ?: 0,
                    backupWaypointCount = backupInfo?.waypointCount ?: 0,
                    backupForecastCount = backupInfo?.forecastCount ?: 0,
                    routeSummaries = routes
                        .sortedByDescending { item -> item.route.updatedAt }
                        .take(3)
                        .map { item ->
                            "${item.route.routeName} · точек ${item.waypointCount}"
                        }
                )
            }.onSuccess { loadedState ->
                _uiState.value = loadedState.copy(
                    isSyncing = _uiState.value.isSyncing,
                    isExportingBackup = _uiState.value.isExportingBackup,
                    isImportingBackup = _uiState.value.isImportingBackup,
                    isLoggingOut = _uiState.value.isLoggingOut,
                    logoutCompleted = _uiState.value.logoutCompleted,
                    infoMessage = _uiState.value.infoMessage
                )
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Не удалось загрузить профиль"
                    )
                }
            }
        }
    }

    private suspend fun calculatePendingSyncCount(
        lastSyncTimestamp: Long?,
        routes: List<com.example.myapplication.domain.usecase.RouteWithWaypointCount>
    ): Int {
        if (routes.isEmpty()) return 0
        if (lastSyncTimestamp == null) return routes.size
        return coroutineScope {
            routes.map { item ->
                async {
                    RouteSyncPendingResolver.isPendingSync(
                        lastSyncTimestamp = lastSyncTimestamp,
                        routeUpdatedAt = item.route.updatedAt,
                        bundles = runCatching {
                            weatherRepository.getForecastBundlesByRouteId(item.route.id)
                        }.getOrDefault(emptyList())
                    )
                }
            }.awaitAll().count { isDirty -> isDirty }
        }
    }

    private fun buildSyncMessage(result: SyncResult): String {
        val summary = "маршрутов: ${result.routeCount}, точек: ${result.waypointCount}, прогнозов: ${result.forecastCount}"
        return when (result.action) {
            SyncAction.UPLOAD -> "Mock cloud sync: локальные данные выгружены, $summary"
            SyncAction.DOWNLOAD -> "Mock cloud sync: данные восстановлены из mock cloud, $summary"
            SyncAction.NO_CHANGES -> "Mock cloud sync: изменений нет, $summary"
        }
    }
}
