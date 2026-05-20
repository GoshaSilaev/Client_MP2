package com.example.myapplication.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.model.GeoPoint
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private const val EDITOR_MAP_BOUNDS_PADDING = 120
private const val EDITOR_MAP_VIEWPORT_RETRY_DELAY_MS = 50L
private const val EDITOR_MAP_VIEWPORT_RETRY_LIMIT = 10

@Composable
fun OsmRoutePreviewMap(
    geoPoints: List<GeoPoint>,
    markers: List<RouteSketchMarker>,
    modifier: Modifier = Modifier,
    focusedPoint: GeoPoint? = null
) {
    val focusedMarker = focusedPoint
        ?.takeIf { point ->
            markers.none { marker ->
                marker.point.latitude == point.latitude &&
                    marker.point.longitude == point.longitude &&
                    marker.isSelected
            }
        }
        ?.let { point -> RouteSketchMarker(point = point, isSelected = true) }
    RouteSketchMap(
        geoPoints = geoPoints,
        markers = markers + listOfNotNull(focusedMarker),
        modifier = modifier.fillMaxWidth(),
        height = 260.dp
    )
}

@Composable
fun EditableRouteMap(
    geoPoints: List<GeoPoint>,
    selectedIndex: Int?,
    onAddPoint: (GeoPoint) -> Unit,
    onMovePoint: (Int, GeoPoint) -> Unit,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stopIndexes: Set<Int> = emptySet()
) {
    RouteGeometryEditorMap(
        geoPoints = geoPoints,
        selectedIndex = selectedIndex,
        stopIndexes = stopIndexes,
        onAddPoint = onAddPoint,
        onMovePoint = onMovePoint,
        onSelectPoint = onSelectPoint,
        modifier = modifier
    )
}

@Composable
fun RouteGeometryEditorMap(
    geoPoints: List<GeoPoint>,
    selectedIndex: Int?,
    onAddPoint: (GeoPoint) -> Unit,
    onMovePoint: (Int, GeoPoint) -> Unit,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stopIndexes: Set<Int> = emptySet()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnAddPoint = rememberUpdatedState(onAddPoint)
    val latestOnMovePoint = rememberUpdatedState(onMovePoint)
    val latestOnSelectPoint = rememberUpdatedState(onSelectPoint)
    configureOsmDroid(context)

    val mapModifier = modifier
        .fillMaxWidth()
        .height(280.dp)
        .clip(RoundedCornerShape(16.dp))

    if (!rememberDeferredOsmMapCreation()) {
        OsmMapPlaceholder(modifier = mapModifier)
        return
    }

    val mapView = rememberEditorMapView(context)
    BindMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    val mapPoints = remember(geoPoints) {
        geoPoints.mapIndexedNotNull { index, point ->
            point.takeIf { it.isValidMapPoint() }?.let { validPoint ->
                IndexedGeoPoint(index = index, point = validPoint)
            }
        }
    }
    val viewportKey = remember(mapPoints) {
        EditorViewportKey(
            pointCount = mapPoints.size,
            pointsFingerprint = mapPoints.indexedPointFingerprint()
        )
    }
    val lastViewportKey = remember { mutableStateOf<EditorViewportKey?>(null) }
    val renderKey = remember(geoPoints, selectedIndex, stopIndexes) {
        EditorRenderKey(
            pointCount = geoPoints.size,
            pointsFingerprint = geoPoints.pointFingerprint(),
            selectedIndex = selectedIndex,
            stopIndexesFingerprint = stopIndexes.indexFingerprint()
        )
    }
    val lastRenderKey = remember { mutableStateOf<EditorRenderKey?>(null) }

    AndroidView(
        factory = { mapView },
        modifier = mapModifier,
        update = { view ->
            if (lastRenderKey.value == renderKey) return@AndroidView
            lastRenderKey.value = renderKey
            runCatching {
                renderEditorMap(
                    view = view,
                    mapPoints = mapPoints,
                    selectedIndex = selectedIndex,
                    stopIndexes = stopIndexes,
                    onAddPoint = { point -> latestOnAddPoint.value(point) },
                    onMovePoint = { index, point -> latestOnMovePoint.value(index, point) },
                    onSelectPoint = { index -> latestOnSelectPoint.value(index) },
                    viewportKey = viewportKey,
                    lastViewportKey = lastViewportKey
                )
            }.onFailure {
                lastRenderKey.value = null
                runCatching { view.overlays.clear() }
            }
        }
    )
}

private fun renderEditorMap(
    view: MapView,
    mapPoints: List<IndexedGeoPoint>,
    selectedIndex: Int?,
    stopIndexes: Set<Int>,
    onAddPoint: (GeoPoint) -> Unit,
    onMovePoint: (Int, GeoPoint) -> Unit,
    onSelectPoint: (Int) -> Unit,
    viewportKey: EditorViewportKey,
    lastViewportKey: MutableState<EditorViewportKey?>
) {
    view.overlays.clear()
    val eventsOverlay = MapEventsOverlay(
        object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: OsmGeoPoint?): Boolean {
                if (p == null) return false
                val point = GeoPoint(p.latitude, p.longitude)
                if (!point.isValidMapPoint()) return false
                onAddPoint(point)
                return true
            }

            override fun longPressHelper(p: OsmGeoPoint?): Boolean = false
        }
    )
    view.overlays.add(0, eventsOverlay)

    if (mapPoints.size > 1) {
        val polyline = Polyline().apply {
            setPoints(mapPoints.map { indexed -> indexed.point.toOsmPoint() })
            outlinePaint.color = android.graphics.Color.BLUE
            outlinePaint.strokeWidth = 8f
        }
        view.overlays.add(polyline)
    }

    mapPoints.forEach { indexedPoint ->
        val index = indexedPoint.index
        val point = indexedPoint.point
        val isSelected = selectedIndex == index
        val isStop = index in stopIndexes
        val marker = Marker(view).apply {
            position = point.toOsmPoint()
            title = if (isStop) "Остановка ${index + 1}" else "Точка ${index + 1}"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            setDraggable(true)
            setTintedDefaultIcon(
                context = view.context,
                color = when {
                    isSelected -> android.graphics.Color.rgb(0, 95, 204)
                    isStop -> android.graphics.Color.rgb(208, 145, 0)
                    else -> android.graphics.Color.rgb(24, 104, 43)
                },
                isFocused = isSelected
            )
            setOnMarkerClickListener { _, _ ->
                onSelectPoint(index)
                true
            }
            setOnMarkerDragListener(
                object : Marker.OnMarkerDragListener {
                    override fun onMarkerDrag(marker: Marker) = Unit

                    override fun onMarkerDragEnd(marker: Marker) {
                        val newPosition = marker.position
                        val movedPoint = GeoPoint(
                            latitude = newPosition.latitude,
                            longitude = newPosition.longitude
                        )
                        if (movedPoint.isValidMapPoint()) {
                            onMovePoint(index, movedPoint)
                        }
                    }

                    override fun onMarkerDragStart(marker: Marker) {
                        onSelectPoint(index)
                    }
                }
            )
        }
        view.overlays.add(marker)
    }

    fitMapToPoints(
        view = view,
        geoPoints = mapPoints.map { indexed -> indexed.point },
        viewportKey = viewportKey,
        lastViewportKey = lastViewportKey
    )
}

@Composable
private fun BindMapLifecycle(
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
                mapView.overlays.clear()
                mapView.invalidate()
                mapView.onDetach()
            }
        }
    }
}

@Composable
private fun rememberEditorMapView(
    context: Context
): MapView {
    return remember(context) {
        configureOsmDroid(context)
        MapView(context).apply {
            setTileSource(RoutePlannerTileSource)
            preferOfflineTileCache()
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            controller.setZoom(12.0)
        }
    }
}

private fun fitMapToPoints(
    view: MapView,
    geoPoints: List<GeoPoint>,
    focusedPoint: GeoPoint? = null,
    viewportKey: EditorViewportKey,
    lastViewportKey: MutableState<EditorViewportKey?>
) {
    if (lastViewportKey.value == viewportKey) return

    if (focusedPoint != null) {
        view.controller.setZoom(14.5)
        view.controller.setCenter(focusedPoint.toOsmPoint())
        lastViewportKey.value = viewportKey
        return
    }

    when {
        geoPoints.isEmpty() -> {
            view.controller.setZoom(10.0)
            view.controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
            lastViewportKey.value = viewportKey
        }

        geoPoints.size == 1 -> {
            val point = geoPoints.first()
            view.controller.setZoom(13.5)
            view.controller.setCenter(point.toOsmPoint())
            lastViewportKey.value = viewportKey
        }

        else -> {
            val minLat = geoPoints.minOf { point -> point.latitude }
            val maxLat = geoPoints.maxOf { point -> point.latitude }
            val minLon = geoPoints.minOf { point -> point.longitude }
            val maxLon = geoPoints.maxOf { point -> point.longitude }
            val boundingBox = BoundingBox(maxLat, maxLon, minLat, minLon)
            lastViewportKey.value = viewportKey
            zoomEditorMapToBoundingBoxWhenReady(
                view = view,
                boundingBox = boundingBox,
                viewportKey = viewportKey,
                lastViewportKey = lastViewportKey
            )
        }
    }
}

private fun zoomEditorMapToBoundingBoxWhenReady(
    view: MapView,
    boundingBox: BoundingBox,
    viewportKey: EditorViewportKey,
    lastViewportKey: MutableState<EditorViewportKey?>,
    attempt: Int = 0
) {
    if (lastViewportKey.value != viewportKey) return
    val canZoom = view.isAttachedToWindow && view.width > 0 && view.height > 0
    if (canZoom) {
        runCatching {
            view.zoomToBoundingBox(boundingBox, false, EDITOR_MAP_BOUNDS_PADDING)
            view.invalidate()
        }.onFailure {
            lastViewportKey.value = null
        }
        return
    }

    if (!view.isAttachedToWindow && attempt > 0) return
    if (attempt >= EDITOR_MAP_VIEWPORT_RETRY_LIMIT) {
        lastViewportKey.value = null
        return
    }

    view.postDelayed(
        {
            zoomEditorMapToBoundingBoxWhenReady(
                view = view,
                boundingBox = boundingBox,
                viewportKey = viewportKey,
                lastViewportKey = lastViewportKey,
                attempt = attempt + 1
            )
        },
        EDITOR_MAP_VIEWPORT_RETRY_DELAY_MS
    )
}

private data class EditorViewportKey(
    val pointCount: Int,
    val pointsFingerprint: Long
)

private data class EditorRenderKey(
    val pointCount: Int,
    val pointsFingerprint: Long,
    val selectedIndex: Int?,
    val stopIndexesFingerprint: Long
)

private data class IndexedGeoPoint(
    val index: Int,
    val point: GeoPoint
)

private fun List<GeoPoint>.pointFingerprint(): Long {
    var result = 1L
    forEach { point ->
        result = 31L * result + java.lang.Double.doubleToLongBits(point.latitude)
        result = 31L * result + java.lang.Double.doubleToLongBits(point.longitude)
    }
    return result
}

private fun List<IndexedGeoPoint>.indexedPointFingerprint(): Long {
    var result = 1L
    forEach { indexed ->
        result = 31L * result + indexed.index
        result = 31L * result + java.lang.Double.doubleToLongBits(indexed.point.latitude)
        result = 31L * result + java.lang.Double.doubleToLongBits(indexed.point.longitude)
    }
    return result
}

private fun Set<Int>.indexFingerprint(): Long {
    var result = 1L
    sorted().forEach { index ->
        result = 31L * result + index
    }
    return result
}

private fun GeoPoint.isValidMapPoint(): Boolean {
    return latitude.isFinite() &&
        longitude.isFinite() &&
        latitude in -90.0..90.0 &&
        longitude in -180.0..180.0
}

private fun GeoPoint.toOsmPoint(): OsmGeoPoint {
    return OsmGeoPoint(
        latitude.coerceIn(-90.0, 90.0),
        longitude.coerceIn(-180.0, 180.0)
    )
}
