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
    val viewportKey = remember(geoPoints) {
        EditorViewportKey(
            pointCount = geoPoints.size,
            pointsFingerprint = geoPoints.pointFingerprint()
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
            view.overlays.clear()
            val eventsOverlay = MapEventsOverlay(
                object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: OsmGeoPoint?): Boolean {
                        if (p == null) return false
                        latestOnAddPoint.value(GeoPoint(p.latitude, p.longitude))
                        return true
                    }

                    override fun longPressHelper(p: OsmGeoPoint?): Boolean = false
                }
            )
            view.overlays.add(0, eventsOverlay)

            if (geoPoints.size > 1) {
                val polyline = Polyline().apply {
                    setPoints(geoPoints.map { point -> OsmGeoPoint(point.latitude, point.longitude) })
                    outlinePaint.color = android.graphics.Color.BLUE
                    outlinePaint.strokeWidth = 8f
                }
                view.overlays.add(polyline)
            }

            geoPoints.forEachIndexed { index, point ->
                val isSelected = selectedIndex == index
                val isStop = index in stopIndexes
                val marker = Marker(view).apply {
                    position = OsmGeoPoint(point.latitude, point.longitude)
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
                        latestOnSelectPoint.value(index)
                        true
                    }
                    setOnMarkerDragListener(
                        object : Marker.OnMarkerDragListener {
                            override fun onMarkerDrag(marker: Marker) = Unit

                            override fun onMarkerDragEnd(marker: Marker) {
                                val newPosition = marker.position
                                latestOnMovePoint.value(
                                    index,
                                    GeoPoint(
                                        latitude = newPosition.latitude,
                                        longitude = newPosition.longitude
                                    )
                                )
                            }

                            override fun onMarkerDragStart(marker: Marker) {
                                latestOnSelectPoint.value(index)
                            }
                        }
                    )
                }
                view.overlays.add(marker)
            }

            fitMapToPoints(
                view = view,
                geoPoints = geoPoints,
                viewportKey = viewportKey,
                lastViewportKey = lastViewportKey
            )
        }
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
            mapView.onPause()
            mapView.overlays.clear()
            mapView.invalidate()
            mapView.onDetach()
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
        view.controller.setCenter(OsmGeoPoint(focusedPoint.latitude, focusedPoint.longitude))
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
            view.controller.setCenter(OsmGeoPoint(point.latitude, point.longitude))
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
        view.zoomToBoundingBox(boundingBox, false, EDITOR_MAP_BOUNDS_PADDING)
        view.invalidate()
        return
    }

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

private fun List<GeoPoint>.pointFingerprint(): Long {
    var result = 1L
    forEach { point ->
        result = 31L * result + java.lang.Double.doubleToLongBits(point.latitude)
        result = 31L * result + java.lang.Double.doubleToLongBits(point.longitude)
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
