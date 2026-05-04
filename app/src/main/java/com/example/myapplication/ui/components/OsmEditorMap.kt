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
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

@Composable
fun OsmRoutePreviewMap(
    geoPoints: List<GeoPoint>,
    markers: List<RouteSketchMarker>,
    focusedPoint: GeoPoint? = null,
    modifier: Modifier = Modifier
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
    modifier: Modifier = Modifier
) {
    RouteGeometryEditorMap(
        geoPoints = geoPoints,
        selectedIndex = selectedIndex,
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
    modifier: Modifier = Modifier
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
    bindMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    val viewportKey = remember(geoPoints) {
        viewportKeyForPoints(geoPoints)
    }
    val lastViewportKey = remember { mutableStateOf<String?>(null) }
    val renderKey = remember(geoPoints, selectedIndex) {
        editorRenderKey(
            geoPoints = geoPoints,
            selectedIndex = selectedIndex
        )
    }
    val lastRenderKey = remember { mutableStateOf<String?>(null) }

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
                val marker = Marker(view).apply {
                    position = OsmGeoPoint(point.latitude, point.longitude)
                    title = "Точка ${index + 1}"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setDraggable(true)
                    setTintedDefaultIcon(
                        if (selectedIndex == index) {
                            android.graphics.Color.rgb(0, 95, 204)
                        } else {
                            android.graphics.Color.rgb(24, 104, 43)
                        }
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
private fun bindMapLifecycle(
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
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            controller.setZoom(12.0)
        }
    }
}

private fun configureOsmDroid(context: Context) {
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        setMapViewRecyclerFriendly(true)
        setTileDownloadThreads(1)
        setTileFileSystemThreads(1)
        setTileDownloadMaxQueueSize(8)
        setTileFileSystemMaxQueueSize(8)
        setCacheMapTileCount(32)
        setCacheMapTileOvershoot(4)
    }
}

private fun fitMapToPoints(
    view: MapView,
    geoPoints: List<GeoPoint>,
    focusedPoint: GeoPoint? = null,
    viewportKey: String,
    lastViewportKey: MutableState<String?>
) {
    if (lastViewportKey.value == viewportKey) return
    lastViewportKey.value = viewportKey

    if (focusedPoint != null) {
        view.controller.setZoom(14.5)
        view.controller.setCenter(OsmGeoPoint(focusedPoint.latitude, focusedPoint.longitude))
        return
    }

    when {
        geoPoints.isEmpty() -> {
            view.controller.setZoom(10.0)
            view.controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
        }

        geoPoints.size == 1 -> {
            val point = geoPoints.first()
            view.controller.setZoom(13.5)
            view.controller.setCenter(OsmGeoPoint(point.latitude, point.longitude))
        }

        else -> {
            val minLat = geoPoints.minOf { point -> point.latitude }
            val maxLat = geoPoints.maxOf { point -> point.latitude }
            val minLon = geoPoints.minOf { point -> point.longitude }
            val maxLon = geoPoints.maxOf { point -> point.longitude }
            val boundingBox = BoundingBox(maxLat, maxLon, minLat, minLon)
            view.post {
                if (view.isAttachedToWindow) {
                    view.zoomToBoundingBox(boundingBox, false, 120)
                }
            }
        }
    }
}

private fun viewportKeyForPoints(
    geoPoints: List<GeoPoint>,
    focusedPoint: GeoPoint? = null
): String = buildString {
    focusedPoint?.let { point ->
        append("focus=")
            .append(point.latitude)
            .append(',')
            .append(point.longitude)
            .append(';')
    }
    geoPoints.forEach { point ->
        append(point.latitude)
            .append(',')
            .append(point.longitude)
            .append(';')
    }
}

private fun editorRenderKey(
    geoPoints: List<GeoPoint>,
    selectedIndex: Int?
): String = buildString {
    append("selected=").append(selectedIndex).append(';')
    append(viewportKeyForPoints(geoPoints))
}
