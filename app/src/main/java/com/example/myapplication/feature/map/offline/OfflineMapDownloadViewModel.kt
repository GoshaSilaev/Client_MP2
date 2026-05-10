package com.example.myapplication.feature.map.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.offline.OfflineMapRegionRepository
import com.example.myapplication.model.OfflineMapRegion
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OfflineMapDownloadViewModel(
    private val repository: OfflineMapRegionRepository = AppContainer.offlineMapRegionRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idFactory: () -> String = { "offline-${UUID.randomUUID()}" }
) : ViewModel() {

    private val _uiState = MutableStateFlow(OfflineMapUiState())
    val uiState: StateFlow<OfflineMapUiState> = _uiState.asStateFlow()
    private var isDraftNameEdited = false

    init {
        viewModelScope.launch {
            repository.regions.collect { regions ->
                _uiState.update { state ->
                    state.copy(
                        regions = regions,
                        draftName = if (!isDraftNameEdited) {
                            nextDefaultName(regions)
                        } else {
                            state.draftName
                        }
                    )
                }
            }
        }
    }

    fun onDraftNameChange(name: String) {
        isDraftNameEdited = true
        _uiState.update { state ->
            state.copy(draftName = name, message = null, errorMessage = null)
        }
    }

    fun clearMessages() {
        _uiState.update { state ->
            state.copy(message = null, errorMessage = null)
        }
    }

    fun saveDownloadedRegion(
        regionId: String?,
        name: String,
        tileSource: String,
        north: Double,
        east: Double,
        south: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        tileCount: Int
    ) {
        viewModelScope.launch {
            runCatching {
                val existing = regionId?.let { repository.getRegion(it) }
                val now = clock()
                val cleanName = name.trim()
                    .ifBlank { existing?.name.orEmpty() }
                    .ifBlank { nextDefaultName(_uiState.value.regions) }
                val region = OfflineMapRegion(
                    id = existing?.id ?: regionId ?: idFactory(),
                    name = cleanName,
                    tileSource = tileSource,
                    north = north,
                    east = east,
                    south = south,
                    west = west,
                    minZoom = minZoom,
                    maxZoom = maxZoom,
                    tileCount = tileCount,
                    downloadedTileCount = tileCount,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    lastDownloadedAt = now
                )

                repository.saveRegion(region)
                if (existing == null && regionId == null) {
                    isDraftNameEdited = false
                }
                val regionsAfterSave = _uiState.value.regions
                    .filterNot { it.id == region.id }
                    .plus(region)
                _uiState.update { state ->
                    state.copy(
                        draftName = if (existing == null && regionId == null) {
                            nextDefaultName(regionsAfterSave)
                        } else {
                            state.draftName
                        },
                        message = if (existing == null && regionId == null) {
                            "Область \"${region.name}\" сохранена."
                        } else {
                            "Область \"${region.name}\" обновлена."
                        },
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        message = null,
                        errorMessage = error.message ?: "Не удалось сохранить область."
                    )
                }
            }
        }
    }

    fun deleteRegion(regionId: String, regionName: String) {
        viewModelScope.launch {
            runCatching {
                repository.deleteRegion(regionId)
                _uiState.update { state ->
                    state.copy(
                        message = "Область \"$regionName\" удалена.",
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        message = null,
                        errorMessage = error.message ?: "Не удалось удалить область."
                    )
                }
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { state ->
            state.copy(message = null, errorMessage = message)
        }
    }

    private fun nextDefaultName(regions: List<OfflineMapRegion>): String {
        return "Область ${regions.size + 1}"
    }
}

data class OfflineMapUiState(
    val regions: List<OfflineMapRegion> = emptyList(),
    val draftName: String = "",
    val message: String? = null,
    val errorMessage: String? = null
)
