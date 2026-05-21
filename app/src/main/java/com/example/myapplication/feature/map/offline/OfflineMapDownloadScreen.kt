package com.example.myapplication.feature.map.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.model.OfflineMapRegion
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.OsmMapPlaceholder
import com.example.myapplication.ui.components.RoutePlannerOfflineTileSource
import com.example.myapplication.ui.components.RoutePlannerTileSource
import com.example.myapplication.ui.components.configureOsmDroid
import com.example.myapplication.ui.components.installMapGestureParentInterceptor
import com.example.myapplication.ui.components.preferOfflineTileCache
import com.example.myapplication.ui.components.rememberDeferredOsmMapCreation
import com.example.myapplication.ui.components.reloadTilesFromOfflineCache
import com.example.myapplication.ui.components.routePlannerOfflineTileSourceAcceptsBulkDownload
import com.example.myapplication.ui.format.formatTimestamp
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.modules.TileWriter
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView

private const val MIN_OFFLINE_ZOOM = 4
private const val MAX_OFFLINE_ZOOM = 17
private const val DEFAULT_OFFLINE_MAX_ZOOM = 13
private const val MAX_TILE_DOWNLOAD_COUNT = 1_800
private const val OFFLINE_MAP_CREATION_DELAY_MS = 850L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineMapDownloadScreen(
    onBack: () -> Unit
) {
    val viewModel: OfflineMapDownloadViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Офлайн-карта") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (rememberDeferredOsmMapCreation(delayMillis = OFFLINE_MAP_CREATION_DELAY_MS)) {
                OfflineMapDownloadContent(
                    uiState = uiState,
                    viewModel = viewModel
                )
            } else {
                OsmMapPlaceholder(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

@Composable
private fun OfflineMapDownloadContent(
    uiState: OfflineMapUiState,
    viewModel: OfflineMapDownloadViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val mapView = rememberOfflineMapView(context)
    var selectedMaxZoom by remember { mutableIntStateOf(DEFAULT_OFFLINE_MAX_ZOOM) }
    var currentMapZoom by remember { mutableDoubleStateOf(currentOfflineZoom(mapView)) }
    var selection by remember { mutableStateOf<OfflineMapSelection?>(null) }
    var downloadState by remember { mutableStateOf<OfflineDownloadState>(OfflineDownloadState.Idle) }
    var activeTask by remember { mutableStateOf<CacheManager.CacheManagerTask?>(null) }
    var activeCacheManager by remember { mutableStateOf<OfflineCacheManagerHandle?>(null) }
    var activeOperationJob by remember { mutableStateOf<Job?>(null) }
    var selectionUpdateJob by remember { mutableStateOf<Job?>(null) }
    var lastSelectionKey by remember { mutableStateOf<OfflineSelectionKey?>(null) }
    var pendingDeleteRegion by remember { mutableStateOf<OfflineMapRegion?>(null) }
    var cacheErrorMessage by remember { mutableStateOf<String?>(null) }
    val latestTask = rememberUpdatedState(activeTask)
    val latestCacheManager = rememberUpdatedState(activeCacheManager)
    val latestOperationJob = rememberUpdatedState(activeOperationJob)
    val latestSelectionUpdateJob = rememberUpdatedState(selectionUpdateJob)

    val isBulkDownloadSupported = remember { routePlannerOfflineTileSourceAcceptsBulkDownload() }

    BindOfflineMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    DisposableEffect(Unit) {
        onDispose {
            latestTask.value?.cancelDownload()
            latestOperationJob.value?.cancel()
            latestSelectionUpdateJob.value?.cancel()
            latestCacheManager.value?.close()
        }
    }

    fun postToMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    fun scheduleSelectionUpdate(debounceMs: Long = 140L) {
        selectionUpdateJob?.cancel()
        selectionUpdateJob = coroutineScope.launch {
            delay(debounceMs)
            val nextMapZoom = currentOfflineZoom(mapView)
            currentMapZoom = nextMapZoom
            val minZoom = offlineDownloadMinZoomForCurrentZoom(nextMapZoom)
            val maxZoom = selectedMaxZoom.coerceIn(minZoom, MAX_OFFLINE_ZOOM)
            if (selectedMaxZoom != maxZoom) {
                selectedMaxZoom = maxZoom
            }
            val bounds = computeVisibleMapBounds(
                view = mapView,
                minZoom = minZoom,
                maxZoom = maxZoom
            )
            if (bounds == null) {
                selection = null
                lastSelectionKey = null
                return@launch
            }
            val selectionKey = bounds.toSelectionKey()
            if (lastSelectionKey == selectionKey && selection?.tileCount != null) return@launch
            lastSelectionKey = selectionKey
            selection = OfflineMapSelection(
                boundingBox = bounds.boundingBox,
                minZoom = bounds.minZoom,
                maxZoom = bounds.maxZoom,
                tileCount = null
            )

            val tileCount = withContext(Dispatchers.Default) {
                possibleTilesInArea(bounds.boundingBox, bounds.minZoom, bounds.maxZoom)
            }
            if (!isActive || lastSelectionKey != selectionKey) return@launch
            selection = OfflineMapSelection(
                boundingBox = bounds.boundingBox,
                minZoom = bounds.minZoom,
                maxZoom = bounds.maxZoom,
                tileCount = tileCount
            )
        }
    }

    fun applyMaxZoom(maxZoom: Int) {
        val minZoom = offlineDownloadMinZoomForCurrentZoom(currentOfflineZoom(mapView))
        val nextMaxZoom = maxZoom.coerceIn(minZoom, MAX_OFFLINE_ZOOM)
        selectedMaxZoom = nextMaxZoom
        lastSelectionKey = null
        selection = selection?.copy(
            minZoom = minZoom,
            maxZoom = nextMaxZoom,
            tileCount = null
        )
        mapView.post { scheduleSelectionUpdate(debounceMs = 0L) }
    }

    DisposableEffect(mapView) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                scheduleSelectionUpdate()
                return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                scheduleSelectionUpdate()
                return false
            }
        }
        val firstLayoutListener = MapView.OnFirstLayoutListener { _, _, _, _, _ ->
            scheduleSelectionUpdate(debounceMs = 0L)
        }
        mapView.addMapListener(listener)
        mapView.addOnFirstLayoutListener(firstLayoutListener)
        mapView.post { scheduleSelectionUpdate(debounceMs = 0L) }
        onDispose {
            runCatching { mapView.removeMapListener(listener) }
            runCatching { mapView.removeOnFirstLayoutListener(firstLayoutListener) }
        }
    }

    LaunchedEffect(selectedMaxZoom) {
        mapView.post { scheduleSelectionUpdate(debounceMs = 0L) }
    }

    fun stopActiveOperation() {
        activeOperationJob?.cancel()
        activeOperationJob = null
        activeTask?.cancelDownload()
        activeTask = null
        activeCacheManager?.close()
        activeCacheManager = null
        downloadState = OfflineDownloadState.Canceled
    }

    fun createOfflineCacheManagerOrReportError(context: Context): OfflineCacheManagerHandle? {
        return runCatching { createOfflineCacheManager(context.applicationContext) }
            .onSuccess { cacheErrorMessage = null }
            .getOrElse { error ->
                cacheErrorMessage = error.message ?: "Кэш карты недоступен на этом устройстве."
                downloadState = OfflineDownloadState.Error(message = cacheErrorMessage.orEmpty())
                null
            }
    }

    fun finishCacheOperation(
        cacheManagerHandle: OfflineCacheManagerHandle,
        onCurrentOperation: () -> Unit
    ) {
        if (activeCacheManager !== cacheManagerHandle) {
            cacheManagerHandle.close()
            return
        }

        activeTask = null
        activeCacheManager = null
        cacheManagerHandle.close()
        onCurrentOperation()
    }

    fun startDownload(request: OfflineRegionDownloadRequest) {
        if (!isBulkDownloadSupported) {
            downloadState = OfflineDownloadState.Error(
                message = "Источник карты ${RoutePlannerOfflineTileSource.name()} не поддерживает офлайн-загрузку."
            )
            return
        }
        activeOperationJob?.cancel()
        activeOperationJob = null
        activeTask?.cancelDownload()
        activeTask = null
        activeCacheManager?.close()
        activeCacheManager = null
        val cacheManagerHandle = createOfflineCacheManagerOrReportError(context = context) ?: return
        activeCacheManager = cacheManagerHandle
        downloadState = OfflineDownloadState.Downloading(
            areaName = request.name,
            totalTiles = request.tileCount,
            completedTiles = 0,
            currentZoom = request.minZoom,
            minZoom = request.minZoom,
            maxZoom = request.maxZoom
        )
        activeTask = cacheManagerHandle.manager.downloadAreaAsyncNoUI(
            context.applicationContext,
            request.boundingBox,
            request.minZoom,
            request.maxZoom,
            object : CacheManager.CacheManagerCallback {
                @Volatile
                private var totalTiles = request.tileCount

                override fun downloadStarted() {
                    postToMain {
                        downloadState = OfflineDownloadState.Downloading(
                            areaName = request.name,
                            totalTiles = totalTiles,
                            completedTiles = 0,
                            currentZoom = request.minZoom,
                            minZoom = request.minZoom,
                            maxZoom = request.maxZoom
                        )
                    }
                }

                override fun setPossibleTilesInArea(possibleTilesInArea: Int) {
                    totalTiles = possibleTilesInArea
                    postToMain {
                        downloadState = OfflineDownloadState.Downloading(
                            areaName = request.name,
                            totalTiles = totalTiles,
                            completedTiles = 0,
                            currentZoom = request.minZoom,
                            minZoom = request.minZoom,
                            maxZoom = request.maxZoom
                        )
                    }
                }

                override fun updateProgress(
                    progress: Int,
                    currentZoom: Int,
                    zoomMin: Int,
                    zoomMax: Int
                ) {
                    postToMain {
                        downloadState = OfflineDownloadState.Downloading(
                            areaName = request.name,
                            totalTiles = totalTiles,
                            completedTiles = progress,
                            currentZoom = currentZoom,
                            minZoom = zoomMin,
                            maxZoom = zoomMax
                        )
                    }
                }

                override fun onTaskComplete() {
                    postToMain {
                        finishCacheOperation(cacheManagerHandle) {
                            viewModel.saveDownloadedRegion(
                                regionId = request.regionId,
                                name = request.name,
                                tileSource = RoutePlannerOfflineTileSource.name(),
                                north = request.boundingBox.latNorth,
                                east = request.boundingBox.lonEast,
                                south = request.boundingBox.latSouth,
                                west = request.boundingBox.lonWest,
                                minZoom = request.minZoom,
                                maxZoom = request.maxZoom,
                                tileCount = totalTiles
                            )
                            downloadState = OfflineDownloadState.Success(
                                message = "Тайлы для \"${request.name}\" загружены."
                            )
                            mapView.reloadTilesFromOfflineCache()
                        }
                    }
                }

                override fun onTaskFailed(errors: Int) {
                    postToMain {
                        finishCacheOperation(cacheManagerHandle) {
                            downloadState = OfflineDownloadState.Error(
                                message = "Не удалось загрузить \"${request.name}\": ошибок $errors."
                            )
                        }
                    }
                }
            }
        )
    }

    fun startDelete(region: OfflineMapRegion) {
        activeTask?.cancelDownload()
        activeTask = null
        activeOperationJob?.cancel()
        activeOperationJob = null
        activeCacheManager?.close()
        activeCacheManager = null
        downloadState = OfflineDownloadState.Cleaning(region.name)
        val deleteJob = coroutineScope.launch {
            val retainedRegions = uiState.regions.filterNot { it.id == region.id }
            val tileIds = withContext(Dispatchers.Default) {
                val retainedTileIds = retainedRegions
                    .flatMap { savedRegion -> savedRegion.tileIds() }
                    .toHashSet()
                region.tileIds().filterNot { tileId -> tileId in retainedTileIds }
            }
            if (!isActive) return@launch
            if (tileIds.isEmpty()) {
                activeOperationJob = null
                viewModel.deleteRegion(region.id, region.name)
                downloadState = OfflineDownloadState.Success(
                    message = "Область \"${region.name}\" удалена из списка."
                )
                return@launch
            }

            val cacheManagerHandle = createOfflineCacheManagerOrReportError(context = context)
                ?: run {
                    activeOperationJob = null
                    return@launch
                }
            activeCacheManager = cacheManagerHandle
            val task = cacheManagerHandle.manager.cleanAreaAsync(
                context.applicationContext,
                tileIds,
                region.minZoom,
                region.maxZoom
            )
            activeTask = task
            activeOperationJob = null
            task.addCallback(
                object : CacheManager.CacheManagerCallback {
                    override fun downloadStarted() = Unit
                    override fun setPossibleTilesInArea(possibleTilesInArea: Int) = Unit
                    override fun updateProgress(
                        progress: Int,
                        currentZoom: Int,
                        zoomMin: Int,
                        zoomMax: Int
                    ) = Unit

                    override fun onTaskComplete() {
                        postToMain {
                            finishCacheOperation(cacheManagerHandle) {
                                viewModel.deleteRegion(region.id, region.name)
                                downloadState = OfflineDownloadState.Success(
                                    message = "Область \"${region.name}\" удалена. Тайлов очищено: ${tileIds.size}."
                                )
                                mapView.reloadTilesFromOfflineCache()
                            }
                        }
                    }

                    override fun onTaskFailed(errors: Int) {
                        postToMain {
                            finishCacheOperation(cacheManagerHandle) {
                                downloadState = OfflineDownloadState.Error(
                                    message = "Не удалось удалить \"${region.name}\": ошибок $errors."
                                )
                            }
                        }
                    }
                }
            )
        }
        activeOperationJob = deleteJob
    }

    pendingDeleteRegion?.let { region ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRegion = null },
            title = { Text("Удалить область?") },
            text = {
                Text("Будут удалены запись \"${region.name}\" и тайлы, которые не нужны другим областям.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteRegion = null
                        startDelete(region)
                    }
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRegion = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    val isBusy = activeTask != null || activeOperationJob != null
    val currentMinZoom = offlineDownloadMinZoomForCurrentZoom(currentMapZoom)
    val currentMaxZoom = selectedMaxZoom.coerceIn(currentMinZoom, MAX_OFFLINE_ZOOM)
    OfflineMapSelector(
        mapView = mapView,
        minZoom = currentMinZoom,
        maxZoom = currentMaxZoom,
        currentZoom = currentMapZoom,
        onMaxZoomChange = { nextZoom ->
            applyMaxZoom(nextZoom)
        },
        selection = selection,
        regions = uiState.regions,
        draftName = uiState.draftName,
        onDraftNameChange = viewModel::onDraftNameChange,
        downloadState = downloadState,
        isCacheAvailable = isBulkDownloadSupported && cacheErrorMessage == null,
        isBusy = isBusy,
        onCancelDownload = ::stopActiveOperation,
        onDownload = {
            val selectedArea = selection ?: return@OfflineMapSelector
            val tileCount = selectedArea.tileCount ?: return@OfflineMapSelector
            val name = uiState.draftName.trim().ifBlank {
                "Область ${uiState.regions.size + 1}"
            }
            startDownload(
                OfflineRegionDownloadRequest(
                    regionId = null,
                    name = name,
                    boundingBox = selectedArea.boundingBox,
                    minZoom = selectedArea.minZoom,
                    maxZoom = selectedArea.maxZoom,
                    tileCount = tileCount
                )
            )
        },
        onFocusRegion = { region ->
            mapView.controller.setZoom(offlineRegionFocusZoom(region))
            mapView.controller.setCenter(
                OsmGeoPoint(
                    (region.north + region.south) / 2.0,
                    (region.east + region.west) / 2.0
                )
            )
            mapView.post { scheduleSelectionUpdate(debounceMs = 0L) }
        },
        onUpdateRegion = { region ->
            startDownload(
                OfflineRegionDownloadRequest(
                    regionId = region.id,
                    name = region.name,
                    boundingBox = region.toBoundingBox(),
                    minZoom = region.minZoom,
                    maxZoom = region.maxZoom,
                    tileCount = region.tileCount
                )
            )
        },
        onDeleteRegion = { region -> pendingDeleteRegion = region }
    )

    uiState.message?.let { message ->
        AppMessageCard(message = message, tone = MessageTone.Success)
    }
    uiState.errorMessage?.let { message ->
        AppMessageCard(message = message, tone = MessageTone.Error)
    }

    if (cacheErrorMessage != null) {
        AppMessageCard(
            message = cacheErrorMessage ?: "Кэш карты недоступен на этом устройстве.",
            tone = MessageTone.Error
        )
    } else if (!isBulkDownloadSupported) {
        AppMessageCard(
            message = "Источник карты ${RoutePlannerOfflineTileSource.name()} не поддерживает сохранение областей.",
            tone = MessageTone.Error
        )
    }

}

@Composable
private fun OfflineMapSelector(
    mapView: MapView,
    minZoom: Int,
    maxZoom: Int,
    currentZoom: Double,
    onMaxZoomChange: (Int) -> Unit,
    selection: OfflineMapSelection?,
    regions: List<OfflineMapRegion>,
    draftName: String,
    onDraftNameChange: (String) -> Unit,
    downloadState: OfflineDownloadState,
    isCacheAvailable: Boolean,
    isBusy: Boolean,
    onCancelDownload: () -> Unit,
    onDownload: () -> Unit,
    onFocusRegion: (OfflineMapRegion) -> Unit,
    onUpdateRegion: (OfflineMapRegion) -> Unit,
    onDeleteRegion: (OfflineMapRegion) -> Unit
) {
    AndroidView(
        factory = { mapView },
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
            .clip(RoundedCornerShape(12.dp)),
        update = {}
    )

    AppSectionCard(
        title = "Видимая область",
        subtitle = selection?.boundsLabel() ?: "Карта готовится"
    ) {
        Text(
            text = "Уровни масштаба",
            style = MaterialTheme.typography.labelLarge
        )
        Text(
            text = "Текущий zoom карты: ${formatZoomLevel(currentZoom)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "От текущего: $minZoom",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "До: $maxZoom",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (minZoom < MAX_OFFLINE_ZOOM) {
            Slider(
                value = maxZoom.toFloat(),
                onValueChange = { nextZoom -> onMaxZoomChange(nextZoom.roundToInt()) },
                valueRange = minZoom.toFloat()..MAX_OFFLINE_ZOOM.toFloat(),
                steps = (MAX_OFFLINE_ZOOM - minZoom - 1).coerceAtLeast(0)
            )
        } else {
            Text(
                text = "Карта уже на максимальном zoom.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        selection?.let { selectedArea ->
            val tileCountLabel = selectedArea.tileCount?.toString() ?: "расчет..."
            Text(
                text = "Масштаб: ${selectedArea.minZoom}-${selectedArea.maxZoom}. Тайлов: $tileCountLabel.",
                style = MaterialTheme.typography.bodyMedium
            )
            if (selectedArea.tileCount != null && selectedArea.tileCount > MAX_TILE_DOWNLOAD_COUNT) {
                AppMessageCard(
                    message = "Слишком большой набор: приблизьте карту или уменьшите верхний zoom. Максимум $MAX_TILE_DOWNLOAD_COUNT тайлов.",
                    tone = MessageTone.Warning
                )
            }
        }
    }

    DownloadPanel(
        selection = selection,
        draftName = draftName,
        onDraftNameChange = onDraftNameChange,
        downloadState = downloadState,
        isCacheAvailable = isCacheAvailable,
        isBusy = isBusy,
        onCancelDownload = onCancelDownload,
        onDownload = onDownload
    )

    SavedRegionsPanel(
        regions = regions,
        isBusy = isBusy,
        onFocusRegion = onFocusRegion,
        onUpdateRegion = onUpdateRegion,
        onDeleteRegion = onDeleteRegion
    )
}

@Composable
private fun DownloadPanel(
    selection: OfflineMapSelection?,
    draftName: String,
    onDraftNameChange: (String) -> Unit,
    downloadState: OfflineDownloadState,
    isCacheAvailable: Boolean,
    isBusy: Boolean,
    onCancelDownload: () -> Unit,
    onDownload: () -> Unit
) {
    val selectedTileCount = selection?.tileCount
    val isAreaReady = selectedTileCount != null &&
        selectedTileCount in 1..MAX_TILE_DOWNLOAD_COUNT &&
        isCacheAvailable

    AppSectionCard(
        title = "Загрузка",
        subtitle = downloadState.statusText()
    ) {
        when (downloadState) {
            is OfflineDownloadState.Downloading -> {
                SimpleProgressBar(progress = downloadState.progress)
                Text(
                    text = "\"${downloadState.areaName}\": ${downloadState.completedTiles}/${downloadState.totalTiles} · zoom ${downloadState.currentZoom}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is OfflineDownloadState.Cleaning -> AppMessageCard(
                message = "Удаляем \"${downloadState.areaName}\".",
                tone = MessageTone.Neutral
            )

            is OfflineDownloadState.Error -> AppMessageCard(
                message = downloadState.message,
                tone = MessageTone.Error
            )

            is OfflineDownloadState.Success -> AppMessageCard(
                message = downloadState.message,
                tone = MessageTone.Success
            )

            OfflineDownloadState.Canceled -> AppMessageCard(
                message = "Загрузка остановлена.",
                tone = MessageTone.Neutral
            )

            OfflineDownloadState.Idle -> Unit
        }

        OutlinedTextField(
            value = draftName,
            onValueChange = onDraftNameChange,
            enabled = !isBusy,
            singleLine = true,
            label = { Text("Название новой области") },
            modifier = Modifier.fillMaxWidth()
        )

        if (isBusy) {
            OutlinedButton(
                onClick = onCancelDownload,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Остановить")
            }
        } else {
            Button(
                onClick = onDownload,
                enabled = isAreaReady,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Скачать новую область")
            }
        }
    }
}

@Composable
private fun SavedRegionsPanel(
    regions: List<OfflineMapRegion>,
    isBusy: Boolean,
    onFocusRegion: (OfflineMapRegion) -> Unit,
    onUpdateRegion: (OfflineMapRegion) -> Unit,
    onDeleteRegion: (OfflineMapRegion) -> Unit
) {
    AppSectionCard(
        title = "Сохраненные области",
        subtitle = if (regions.isEmpty()) {
            "Пока нет загруженных областей"
        } else {
            "Областей: ${regions.size}. Пересечения используют общий кэш тайлов."
        }
    ) {
        regions.forEach { region ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = region.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = region.summaryLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Обновлено: ${region.lastUpdatedLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onFocusRegion(region) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Показать")
                    }
                    OutlinedButton(
                        onClick = { onUpdateRegion(region) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Обновить")
                    }
                }
                OutlinedButton(
                    onClick = { onDeleteRegion(region) },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить")
                }
            }
        }
    }
}

@Composable
private fun SimpleProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun BindOfflineMapLifecycle(
    mapView: MapView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mapView.onPause()
                mapView.invalidate()
                mapView.onDetach()
            }
        }
    }
}

@Composable
private fun rememberOfflineMapView(context: Context): MapView {
    return remember(context) {
        configureOsmDroid(context)
        MapView(context).apply {
            setTileSource(RoutePlannerTileSource)
            preferOfflineTileCache()
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            setMinZoomLevel(MIN_OFFLINE_ZOOM.toDouble())
            setMaxZoomLevel(MAX_OFFLINE_ZOOM.toDouble())
            controller.setZoom(10.0)
            controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
        }
    }
}

private fun createOfflineCacheManager(context: Context): OfflineCacheManagerHandle {
    configureOsmDroid(context)
    val tileWriter = TileWriter()
    return try {
        OfflineCacheManagerHandle(
            manager = CacheManager(
                RoutePlannerOfflineTileSource,
                tileWriter,
                MIN_OFFLINE_ZOOM,
                MAX_OFFLINE_ZOOM
            ),
            tileWriter = tileWriter
        )
    } catch (error: Throwable) {
        tileWriter.onDetach()
        throw error
    }
}

private class OfflineCacheManagerHandle(
    val manager: CacheManager,
    private val tileWriter: TileWriter
) {
    private var isClosed = false

    fun close() {
        if (isClosed) return
        isClosed = true
        manager.cancelAllJobs()
        tileWriter.onDetach()
    }
}

private fun possibleTilesInArea(boundingBox: BoundingBox, minZoom: Int, maxZoom: Int): Int {
    var total = 0L
    for (zoom in minZoom..maxZoom) {
        val rect = CacheManager.getTilesRect(boundingBox, zoom)
        val tileUpperBound = 1 shl zoom
        total += tileRangeSize(rect.left, rect.right, tileUpperBound) *
            tileRangeSize(rect.top, rect.bottom, tileUpperBound)
        if (total > Int.MAX_VALUE) return Int.MAX_VALUE
    }
    return total.toInt()
}

private fun tileRangeSize(start: Int, end: Int, upperBound: Int): Long {
    var safeEnd = end
    while (start > safeEnd) {
        safeEnd += upperBound
    }
    return min(upperBound, safeEnd - start + 1).coerceAtLeast(0).toLong()
}

private fun computeVisibleMapBounds(
    view: MapView,
    minZoom: Int,
    maxZoom: Int
): OfflineMapSelectionBounds? {
    if (view.width <= 0 || view.height <= 0) return null

    val northWest = view.projection.fromPixels(0, 0)
    val southEast = view.projection.fromPixels(view.width, view.height)
    val north = max(northWest.latitude, southEast.latitude).coerceIn(-85.0, 85.0)
    val south = min(northWest.latitude, southEast.latitude).coerceIn(-85.0, 85.0)
    val east = max(northWest.longitude, southEast.longitude).coerceIn(-180.0, 180.0)
    val west = min(northWest.longitude, southEast.longitude).coerceIn(-180.0, 180.0)
    val boundingBox = BoundingBox(north, east, south, west)
    val zoomRange = normalizeOfflineZoomRange(minZoom = minZoom, maxZoom = maxZoom)

    return OfflineMapSelectionBounds(
        boundingBox = boundingBox,
        minZoom = zoomRange.minZoom,
        maxZoom = zoomRange.maxZoom
    )
}

private fun currentOfflineZoom(view: MapView): Double {
    return view.zoomLevelDouble.coerceIn(
        MIN_OFFLINE_ZOOM.toDouble(),
        MAX_OFFLINE_ZOOM.toDouble()
    )
}

internal fun offlineDownloadMinZoomForCurrentZoom(currentZoom: Double): Int {
    return ceil(currentZoom).toInt().coerceIn(MIN_OFFLINE_ZOOM, MAX_OFFLINE_ZOOM)
}

private fun formatZoomLevel(zoom: Double): String {
    return String.format(Locale.US, "%.1f", zoom)
}

internal fun normalizeOfflineZoomRange(minZoom: Int, maxZoom: Int): OfflineZoomRange {
    val safeMin = minZoom.coerceIn(MIN_OFFLINE_ZOOM, MAX_OFFLINE_ZOOM)
    val safeMax = maxZoom.coerceIn(MIN_OFFLINE_ZOOM, MAX_OFFLINE_ZOOM)
    return if (safeMin <= safeMax) {
        OfflineZoomRange(minZoom = safeMin, maxZoom = safeMax)
    } else {
        OfflineZoomRange(minZoom = safeMax, maxZoom = safeMin)
    }
}

internal fun offlineRegionFocusZoom(region: OfflineMapRegion): Double {
    return normalizeOfflineZoomRange(
        minZoom = region.minZoom,
        maxZoom = region.maxZoom
    ).minZoom.toDouble()
}

@Suppress("DEPRECATION")
private fun CacheManager.CacheManagerTask.cancelDownload() {
    cancel(true)
}

private fun OfflineMapSelection.boundsLabel(): String {
    return String.format(
        Locale.US,
        "N %.4f · S %.4f · E %.4f · W %.4f",
        boundingBox.latNorth,
        boundingBox.latSouth,
        boundingBox.lonEast,
        boundingBox.lonWest
    )
}

private fun OfflineMapSelectionBounds.toSelectionKey(): OfflineSelectionKey {
    return OfflineSelectionKey(
        north = boundingBox.latNorth.toSelectionCoordinateKey(),
        east = boundingBox.lonEast.toSelectionCoordinateKey(),
        south = boundingBox.latSouth.toSelectionCoordinateKey(),
        west = boundingBox.lonWest.toSelectionCoordinateKey(),
        minZoom = minZoom,
        maxZoom = maxZoom
    )
}

private fun Double.toSelectionCoordinateKey(): Long {
    return (this * 100_000.0).roundToInt().toLong()
}

private fun OfflineMapRegion.summaryLabel(): String {
    return String.format(
        Locale.US,
        "N %.4f · S %.4f · E %.4f · W %.4f · zoom %d-%d · тайлов %d",
        north,
        south,
        east,
        west,
        minZoom,
        maxZoom,
        downloadedTileCount
    )
}

private fun OfflineMapRegion.lastUpdatedLabel(): String {
    val timestamp = lastDownloadedAt ?: updatedAt
    return formatTimestamp(timestamp)
}

private fun OfflineMapRegion.toBoundingBox(): BoundingBox {
    return BoundingBox(north, east, south, west)
}

private fun OfflineMapRegion.tileIds(): List<Long> {
    return CacheManager.getTilesCoverage(toBoundingBox(), minZoom, maxZoom)
}

private fun OfflineDownloadState.statusText(): String {
    return when (this) {
        OfflineDownloadState.Idle -> "Видимая область сохранится в постоянный кэш карты"
        OfflineDownloadState.Canceled -> "Остановлено"
        is OfflineDownloadState.Downloading -> "Идет загрузка"
        is OfflineDownloadState.Cleaning -> "Идет удаление"
        is OfflineDownloadState.Error -> "Ошибка"
        is OfflineDownloadState.Success -> "Готово"
    }
}

private data class OfflineMapSelection(
    val boundingBox: BoundingBox,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int?
)

private data class OfflineMapSelectionBounds(
    val boundingBox: BoundingBox,
    val minZoom: Int,
    val maxZoom: Int
)

private data class OfflineSelectionKey(
    val north: Long,
    val east: Long,
    val south: Long,
    val west: Long,
    val minZoom: Int,
    val maxZoom: Int
)

internal data class OfflineZoomRange(
    val minZoom: Int,
    val maxZoom: Int
)

private data class OfflineRegionDownloadRequest(
    val regionId: String?,
    val name: String,
    val boundingBox: BoundingBox,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int
)

private sealed interface OfflineDownloadState {
    data object Idle : OfflineDownloadState
    data object Canceled : OfflineDownloadState

    data class Downloading(
        val areaName: String,
        val totalTiles: Int,
        val completedTiles: Int,
        val currentZoom: Int,
        val minZoom: Int,
        val maxZoom: Int
    ) : OfflineDownloadState {
        val progress: Float
            get() = if (totalTiles <= 0) 0f else completedTiles.toFloat() / totalTiles.toFloat()
    }

    data class Cleaning(
        val areaName: String
    ) : OfflineDownloadState

    data class Success(
        val message: String
    ) : OfflineDownloadState

    data class Error(
        val message: String
    ) : OfflineDownloadState
}
