package com.example.myapplication.feature.map.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.OsmMapPlaceholder
import com.example.myapplication.ui.components.RoutePlannerTileSource
import com.example.myapplication.ui.components.configureOsmDroid
import com.example.myapplication.ui.components.installMapGestureParentInterceptor
import com.example.myapplication.ui.components.rememberDeferredOsmMapCreation
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView

private const val MIN_OFFLINE_ZOOM = 4
private const val MAX_OFFLINE_ZOOM = 17
private const val EXTRA_DOWNLOAD_ZOOMS = 2
private const val MAX_TILE_DOWNLOAD_COUNT = 1_800
private const val RECTANGLE_HEIGHT_FACTOR = 0.58f
private const val SQUARE_HEIGHT_LIMIT = 0.78f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineMapDownloadScreen(
    onBack: () -> Unit
) {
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
            if (rememberDeferredOsmMapCreation()) {
                OfflineMapDownloadContent()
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
private fun OfflineMapDownloadContent() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val mapView = rememberOfflineMapView(context)
    var shape by remember { mutableStateOf(SelectionShape.Rectangle) }
    var selectionScale by remember { mutableStateOf(0.72f) }
    var selection by remember { mutableStateOf<OfflineMapSelection?>(null) }
    var downloadState by remember { mutableStateOf<OfflineDownloadState>(OfflineDownloadState.Idle) }
    var activeTask by remember { mutableStateOf<CacheManager.CacheManagerTask?>(null) }
    var selectionUpdateJob by remember { mutableStateOf<Job?>(null) }
    val latestTask = rememberUpdatedState(activeTask)
    val latestSelectionUpdateJob = rememberUpdatedState(selectionUpdateJob)

    val cacheManagerResult = remember(mapView) {
        runCatching { CacheManager(mapView) }
    }
    val cacheManager = cacheManagerResult.getOrNull()

    BindOfflineMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    DisposableEffect(Unit) {
        onDispose {
            latestTask.value?.cancelDownload()
            latestSelectionUpdateJob.value?.cancel()
        }
    }

    fun postToMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    fun scheduleSelectionUpdate(debounceMs: Long = 80L) {
        selectionUpdateJob?.cancel()
        selectionUpdateJob = coroutineScope.launch {
            delay(debounceMs)
            val bounds = computeSelectionBounds(
                view = mapView,
                shape = shape,
                selectionScale = selectionScale
            )
            if (bounds == null) {
                selection = null
                return@launch
            }

            val tileCount = withContext(Dispatchers.Default) {
                cacheManager?.possibleTilesInArea(bounds.boundingBox, bounds.minZoom, bounds.maxZoom) ?: 0
            }
            selection = OfflineMapSelection(
                boundingBox = bounds.boundingBox,
                currentZoom = bounds.currentZoom,
                minZoom = bounds.minZoom,
                maxZoom = bounds.maxZoom,
                tileCount = tileCount
            )
        }
    }

    DisposableEffect(mapView, shape, selectionScale, cacheManager) {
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
            mapView.removeMapListener(listener)
            mapView.removeOnFirstLayoutListener(firstLayoutListener)
        }
    }

    LaunchedEffect(shape, selectionScale) {
        mapView.post { scheduleSelectionUpdate() }
    }

    OfflineMapSelector(
        mapView = mapView,
        shape = shape,
        selectionScale = selectionScale,
        onShapeChange = { nextShape -> shape = nextShape },
        onSelectionScaleChange = { nextScale -> selectionScale = nextScale },
        selection = selection,
        downloadState = downloadState,
        isCacheAvailable = cacheManager != null,
        isDownloading = activeTask != null,
        onCancelDownload = {
            activeTask?.cancelDownload()
            activeTask = null
            downloadState = OfflineDownloadState.Canceled
        },
        onDownload = {
            val selectedArea = selection ?: return@OfflineMapSelector
            val manager = cacheManager ?: return@OfflineMapSelector
            activeTask?.cancelDownload()
            downloadState = OfflineDownloadState.Downloading(
                totalTiles = selectedArea.tileCount,
                completedTiles = 0,
                currentZoom = selectedArea.minZoom,
                minZoom = selectedArea.minZoom,
                maxZoom = selectedArea.maxZoom
            )
            activeTask = manager.downloadAreaAsyncNoUI(
                context.applicationContext,
                selectedArea.boundingBox,
                selectedArea.minZoom,
                selectedArea.maxZoom,
                object : CacheManager.CacheManagerCallback {
                    @Volatile
                    private var totalTiles = selectedArea.tileCount

                    override fun downloadStarted() {
                        postToMain {
                            downloadState = OfflineDownloadState.Downloading(
                                totalTiles = totalTiles,
                                completedTiles = 0,
                                currentZoom = selectedArea.minZoom,
                                minZoom = selectedArea.minZoom,
                                maxZoom = selectedArea.maxZoom
                            )
                        }
                    }

                    override fun setPossibleTilesInArea(possibleTilesInArea: Int) {
                        totalTiles = possibleTilesInArea
                        postToMain {
                            downloadState = OfflineDownloadState.Downloading(
                                totalTiles = totalTiles,
                                completedTiles = 0,
                                currentZoom = selectedArea.minZoom,
                                minZoom = selectedArea.minZoom,
                                maxZoom = selectedArea.maxZoom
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
                            activeTask = null
                            downloadState = OfflineDownloadState.Success(totalTiles)
                            mapView.invalidate()
                        }
                    }

                    override fun onTaskFailed(errors: Int) {
                        postToMain {
                            activeTask = null
                            downloadState = OfflineDownloadState.Error(
                                message = "Не удалось загрузить тайлы: ошибок $errors."
                            )
                        }
                    }
                }
            )
        }
    )

    if (cacheManager == null) {
        AppMessageCard(
            message = cacheManagerResult.exceptionOrNull()?.message
                ?: "Кэш карты недоступен на этом устройстве.",
            tone = MessageTone.Error
        )
    }
}

@Composable
private fun OfflineMapSelector(
    mapView: MapView,
    shape: SelectionShape,
    selectionScale: Float,
    onShapeChange: (SelectionShape) -> Unit,
    onSelectionScaleChange: (Float) -> Unit,
    selection: OfflineMapSelection?,
    downloadState: OfflineDownloadState,
    isCacheAvailable: Boolean,
    isDownloading: Boolean,
    onCancelDownload: () -> Unit,
    onDownload: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view -> view.postInvalidate() }
        )
        SelectionOverlay(
            shape = shape,
            selectionScale = selectionScale,
            modifier = Modifier.align(Alignment.Center)
        )
    }

    AppSectionCard(
        title = "Область",
        subtitle = selection?.boundsLabel() ?: "Карта готовится"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShapeButton(
                text = "Прямоугольник",
                selected = shape == SelectionShape.Rectangle,
                onClick = { onShapeChange(SelectionShape.Rectangle) },
                modifier = Modifier.weight(1f)
            )
            ShapeButton(
                text = "Квадрат",
                selected = shape == SelectionShape.Square,
                onClick = { onShapeChange(SelectionShape.Square) },
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = "Размер",
            style = MaterialTheme.typography.labelLarge
        )
        Slider(
            value = selectionScale,
            onValueChange = onSelectionScaleChange,
            valueRange = 0.38f..0.9f
        )
        selection?.let { selectedArea ->
            Text(
                text = "Масштаб: ${selectedArea.minZoom}-${selectedArea.maxZoom}. Тайлов: ${selectedArea.tileCount}.",
                style = MaterialTheme.typography.bodyMedium
            )
            if (selectedArea.tileCount > MAX_TILE_DOWNLOAD_COUNT) {
                AppMessageCard(
                    message = "Слишком большая область: максимум $MAX_TILE_DOWNLOAD_COUNT тайлов.",
                    tone = MessageTone.Warning
                )
            }
        }
    }

    DownloadPanel(
        selection = selection,
        downloadState = downloadState,
        isCacheAvailable = isCacheAvailable,
        isDownloading = isDownloading,
        onCancelDownload = onCancelDownload,
        onDownload = onDownload
    )
}

@Composable
private fun SelectionOverlay(
    shape: SelectionShape,
    selectionScale: Float,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.primary
    val fillColor = borderColor.copy(alpha = 0.10f)
    val overlayShape = RoundedCornerShape(8.dp)
    val baseModifier = modifier
        .border(3.dp, borderColor, overlayShape)
        .background(fillColor, overlayShape)

    if (shape == SelectionShape.Square) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val side = minOf(maxWidth * selectionScale, maxHeight * SQUARE_HEIGHT_LIMIT)
            Box(
                modifier = baseModifier
                    .align(Alignment.Center)
                    .size(side)
            )
        }
    } else {
        Box(
            modifier = baseModifier
                .fillMaxWidth(selectionScale)
                .fillMaxHeight(rectangleHeightFraction(selectionScale))
        )
    }
}

@Composable
private fun ShapeButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) {
            Text(text)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(text)
        }
    }
}

@Composable
private fun DownloadPanel(
    selection: OfflineMapSelection?,
    downloadState: OfflineDownloadState,
    isCacheAvailable: Boolean,
    isDownloading: Boolean,
    onCancelDownload: () -> Unit,
    onDownload: () -> Unit
) {
    val isAreaReady = selection != null &&
        selection.tileCount in 1..MAX_TILE_DOWNLOAD_COUNT &&
        isCacheAvailable

    AppSectionCard(
        title = "Загрузка",
        subtitle = downloadState.statusText()
    ) {
        when (downloadState) {
            is OfflineDownloadState.Downloading -> {
                SimpleProgressBar(progress = downloadState.progress)
                Text(
                    text = "${downloadState.completedTiles}/${downloadState.totalTiles} · zoom ${downloadState.currentZoom}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is OfflineDownloadState.Error -> AppMessageCard(
                message = downloadState.message,
                tone = MessageTone.Error
            )

            is OfflineDownloadState.Success -> AppMessageCard(
                message = "Сохранено тайлов: ${downloadState.totalTiles}.",
                tone = MessageTone.Success
            )

            OfflineDownloadState.Canceled -> AppMessageCard(
                message = "Загрузка остановлена.",
                tone = MessageTone.Neutral
            )

            OfflineDownloadState.Idle -> Unit
        }

        if (isDownloading) {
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
                Text("Скачать область")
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
            mapView.onPause()
            mapView.invalidate()
            mapView.onDetach()
        }
    }
}

@Composable
private fun rememberOfflineMapView(context: Context): MapView {
    return remember(context) {
        configureOsmDroid(context)
        MapView(context).apply {
            setTileSource(RoutePlannerTileSource)
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            setMinZoomLevel(MIN_OFFLINE_ZOOM.toDouble())
            setMaxZoomLevel(MAX_OFFLINE_ZOOM.toDouble())
            controller.setZoom(10.0)
            controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
        }
    }
}

private fun computeSelectionBounds(
    view: MapView,
    shape: SelectionShape,
    selectionScale: Float
): OfflineMapSelectionBounds? {
    if (view.width <= 0 || view.height <= 0) return null

    val (selectionWidth, selectionHeight) = selectionSizePx(
        viewWidth = view.width,
        viewHeight = view.height,
        shape = shape,
        selectionScale = selectionScale
    )
    val left = ((view.width - selectionWidth) / 2f).roundToInt()
    val top = ((view.height - selectionHeight) / 2f).roundToInt()
    val right = left + selectionWidth
    val bottom = top + selectionHeight
    val northWest = view.projection.fromPixels(left, top)
    val southEast = view.projection.fromPixels(right, bottom)
    val north = max(northWest.latitude, southEast.latitude).coerceIn(-85.0, 85.0)
    val south = min(northWest.latitude, southEast.latitude).coerceIn(-85.0, 85.0)
    val east = max(northWest.longitude, southEast.longitude).coerceIn(-180.0, 180.0)
    val west = min(northWest.longitude, southEast.longitude).coerceIn(-180.0, 180.0)
    val boundingBox = BoundingBox(north, east, south, west)
    val currentZoom = view.zoomLevelDouble.roundToInt().coerceIn(MIN_OFFLINE_ZOOM, MAX_OFFLINE_ZOOM)
    val minZoom = (currentZoom - 1).coerceAtLeast(MIN_OFFLINE_ZOOM)
    val maxZoom = (currentZoom + EXTRA_DOWNLOAD_ZOOMS).coerceAtMost(MAX_OFFLINE_ZOOM)

    return OfflineMapSelectionBounds(
        boundingBox = boundingBox,
        currentZoom = currentZoom,
        minZoom = minZoom,
        maxZoom = maxZoom
    )
}

@Suppress("DEPRECATION")
private fun CacheManager.CacheManagerTask.cancelDownload() {
    cancel(true)
}

private fun selectionSizePx(
    viewWidth: Int,
    viewHeight: Int,
    shape: SelectionShape,
    selectionScale: Float
): Pair<Int, Int> {
    val safeScale = selectionScale.coerceIn(0.38f, 0.9f)
    return if (shape == SelectionShape.Square) {
        val side = min(viewWidth * safeScale, viewHeight * SQUARE_HEIGHT_LIMIT)
            .roundToInt()
            .coerceAtLeast(1)
        side to side
    } else {
        val width = (viewWidth * safeScale).roundToInt().coerceAtLeast(1)
        val height = (viewHeight * rectangleHeightFraction(safeScale))
            .roundToInt()
            .coerceAtLeast(1)
        width to height
    }
}

private fun rectangleHeightFraction(selectionScale: Float): Float {
    return (selectionScale * RECTANGLE_HEIGHT_FACTOR).coerceIn(0.28f, 0.62f)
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

private fun OfflineDownloadState.statusText(): String {
    return when (this) {
        OfflineDownloadState.Idle -> "Выбранная область сохранится в кэш карты"
        OfflineDownloadState.Canceled -> "Остановлено"
        is OfflineDownloadState.Downloading -> "Идет загрузка"
        is OfflineDownloadState.Error -> "Ошибка"
        is OfflineDownloadState.Success -> "Готово"
    }
}

private enum class SelectionShape {
    Rectangle,
    Square
}

private data class OfflineMapSelection(
    val boundingBox: BoundingBox,
    val currentZoom: Int,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int
)

private data class OfflineMapSelectionBounds(
    val boundingBox: BoundingBox,
    val currentZoom: Int,
    val minZoom: Int,
    val maxZoom: Int
)

private sealed interface OfflineDownloadState {
    data object Idle : OfflineDownloadState
    data object Canceled : OfflineDownloadState

    data class Downloading(
        val totalTiles: Int,
        val completedTiles: Int,
        val currentZoom: Int,
        val minZoom: Int,
        val maxZoom: Int
    ) : OfflineDownloadState {
        val progress: Float
            get() = if (totalTiles <= 0) 0f else completedTiles.toFloat() / totalTiles.toFloat()
    }

    data class Success(
        val totalTiles: Int
    ) : OfflineDownloadState

    data class Error(
        val message: String
    ) : OfflineDownloadState
}
