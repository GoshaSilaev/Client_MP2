package com.example.myapplication.feature.account

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountViewModel(
    private val authRepository: AuthRepository,
    private val routeBackupRepository: RouteBackupRepository,
    private val userProfilesRepository: UserProfilesRepository,
    private val getRoutesWithWaypointCountUseCase: GetRoutesWithWaypointCountUseCase,
    private val syncRepository: SyncRepository,
    private val weatherRepository: WeatherRepository
) : ViewModel() {

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    constructor() : this(
        authRepository = AppContainer.authRepository,
        routeBackupRepository = AppContainer.routeBackupRepository,
        userProfilesRepository = AppContainer.userProfilesRepository,
        getRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
        syncRepository = AppContainer.syncRepository,
        weatherRepository = AppContainer.weatherRepository
    )

    private val _uiState = MutableStateFlow(initialUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()
    private var snapshotJob: Job? = null

    init {
        observeCurrentUser()
    }

    fun reload() {
        val currentUser = authRepository.currentUser.value ?: return
        val shouldShowLoading = !_uiState.value.isAuthorized
        loadAccountSnapshot(currentUser, showLoading = shouldShowLoading)
    }

    fun onEditableEmailChange(value: String) {
        _uiState.update { state ->
            state.copy(
                editableEmail = value,
                editableEmailError = null,
                infoMessage = null,
                errorMessage = null
            )
        }
    }

    fun saveProfile() {
        val state = _uiState.value
        if (!state.isAuthorized) {
            _uiState.update { current ->
                current.copy(errorMessage = "Активная сессия не найдена")
            }
            return
        }
        if (state.isGuestMode) {
            _uiState.update { current ->
                current.copy(errorMessage = "В гостевом режиме профиль не редактируется")
            }
            return
        }
        if (state.isUpdatingProfile || state.isSyncing || state.isLoggingOut || state.isExportingBackup || state.isImportingBackup) return

        val normalizedEmail = state.editableEmail.trim().lowercase()
        when {
            normalizedEmail.isBlank() -> {
                _uiState.update { current ->
                    current.copy(
                        editableEmailError = "Введите email",
                        errorMessage = null
                    )
                }
                return
            }

            !emailRegex.matches(normalizedEmail) -> {
                _uiState.update { current ->
                    current.copy(
                        editableEmailError = "Введите корректный email",
                        errorMessage = null
                    )
                }
                return
            }

            normalizedEmail == state.email.trim().lowercase() -> {
                _uiState.update { current ->
                    current.copy(
                        editableEmail = normalizedEmail,
                        editableEmailError = null,
                        infoMessage = "Изменений нет",
                        errorMessage = null
                    )
                }
                return
            }
        }

        val currentUser = authRepository.currentUser.value
            ?: run {
                _uiState.update { current ->
                    current.copy(errorMessage = "Активная сессия не найдена")
                }
                return
            }

        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isUpdatingProfile = true,
                    editableEmail = normalizedEmail,
                    editableEmailError = null,
                    infoMessage = null,
                    errorMessage = null
                )
            }

            runCatching {
                authRepository.updateCurrentUserProfile(
                    currentUser.copy(email = normalizedEmail)
                )
            }.onSuccess {
                _uiState.update { current ->
                    current.copy(
                        isUpdatingProfile = false,
                        infoMessage = "Профиль сохранен"
                    )
                }
            }.onFailure { error ->
                _uiState.update { current ->
                    current.copy(
                        isUpdatingProfile = false,
                        errorMessage = error.toUserMessage("Не удалось обновить профиль")
                    )
                }
            }
        }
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
                state.copy(errorMessage = "Гостевой режим не поддерживает синхронизацию. Войди в учетную запись.")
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
                        errorMessage = error.toUserMessage("Не удалось выполнить синхронизацию")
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
                        infoMessage = "Резервная копия сохранена. Маршрутов: ${result.routeCount}, остановок: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        errorMessage = error.toUserMessage("Не удалось сохранить резервную копию")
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
                        infoMessage = "Резервная копия восстановлена. Маршрутов: ${result.routeCount}, остановок: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
                reload()
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        errorMessage = error.toUserMessage("Не удалось восстановить резервную копию")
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
                        infoMessage = "Резервная копия сохранена. Маршрутов: ${result.routeCount}, остановок: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isExportingBackup = false,
                        errorMessage = error.toUserMessage("Не удалось сохранить резервную копию в файл")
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
                        infoMessage = "Резервная копия восстановлена из файла. Маршрутов: ${result.routeCount}, остановок: ${result.waypointCount}, прогнозов: ${result.forecastCount}",
                        errorMessage = null
                    )
                }
                reload()
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isImportingBackup = false,
                        errorMessage = error.toUserMessage("Не удалось восстановить резервную копию из файла")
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
                            errorMessage = error.toUserMessage("Не удалось выйти из аккаунта")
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

                val state = _uiState.value
                val isNewUser = !state.isAuthorized || state.userId != user.id
                loadAccountSnapshot(user, showLoading = isNewUser)
            }
        }
    }

    private fun initialUiState(): AccountUiState {
        val user = authRepository.currentUser.value ?: return AccountUiState(
            isLoading = false,
            isAuthorized = false
        )
        return AccountUiState(
            isLoading = false,
            isAuthorized = true,
            isGuestMode = GuestSession.isGuest(user),
            userId = user.id,
            email = GuestSession.displayEmail(user),
            editableEmail = if (GuestSession.isGuest(user)) "" else user.email,
            lastSyncTimestamp = if (GuestSession.isGuest(user)) null else user.lastSyncTimestamp
        )
    }

    private fun loadAccountSnapshot(
        user: com.example.myapplication.model.UserProfile,
        showLoading: Boolean
    ) {
        snapshotJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isLoading = showLoading,
                isAuthorized = true,
                isGuestMode = GuestSession.isGuest(user),
                userId = user.id,
                email = GuestSession.displayEmail(user),
                lastSyncTimestamp = user.lastSyncTimestamp,
                errorMessage = null
            )
        }

        snapshotJob = viewModelScope.launch {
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
                    editableEmail = if (GuestSession.isGuest(user)) "" else user.email,
                    lastSyncTimestamp = if (GuestSession.isGuest(user)) null else effectiveLastSync,
                    routeCount = routes.size,
                    waypointCount = waypointCount,
                    forecastCount = syncPreview?.localSummary?.forecastCount ?: 0,
                    pendingSyncCount = pendingSyncCount,
                    remoteRouteCount = syncPreview?.remoteSummary?.routeCount ?: 0,
                    remoteWaypointCount = syncPreview?.remoteSummary?.waypointCount ?: 0,
                    remoteForecastCount = syncPreview?.remoteSummary?.forecastCount ?: 0,
                    remoteLatestContentTimestamp = syncPreview?.remoteSummary?.latestContentTimestamp,
                    remoteSyncPath = syncPreview?.remoteFilePath,
                    nextSyncAction = syncPreview?.suggestedAction?.takeIf { !GuestSession.isGuest(user) },
                    syncPreviewErrorMessage = if (GuestSession.isGuest(user)) {
                        null
                    } else {
                        syncPreviewResult.exceptionOrNull()?.toUserMessage(
                            "Не удалось проверить синхронизацию"
                        )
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
                            "${item.route.routeName} · остановок ${item.waypointCount}"
                        }
                )
            }.onSuccess { loadedState ->
                _uiState.value = loadedState.copy(
                    isUpdatingProfile = _uiState.value.isUpdatingProfile,
                    isSyncing = _uiState.value.isSyncing,
                    isExportingBackup = _uiState.value.isExportingBackup,
                    isImportingBackup = _uiState.value.isImportingBackup,
                    isLoggingOut = _uiState.value.isLoggingOut,
                    logoutCompleted = _uiState.value.logoutCompleted,
                    infoMessage = _uiState.value.infoMessage,
                    editableEmailError = _uiState.value.editableEmailError
                )
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = error.toUserMessage("Не удалось загрузить профиль")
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
        val summary = "маршрутов: ${result.routeCount}, остановок: ${result.waypointCount}, прогнозов: ${result.forecastCount}"
        return when (result.action) {
            SyncAction.UPLOAD -> "Синхронизация: данные отправлены в облако, $summary"
            SyncAction.DOWNLOAD -> "Синхронизация: данные восстановлены из облака, $summary"
            SyncAction.NO_CHANGES -> "Синхронизация: изменений нет, $summary"
        }
    }
}
