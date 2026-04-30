package com.example.myapplication.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val mapModifier = modifier
        .fillMaxWidth()
        .height(260.dp)
        .clip(RoundedCornerShape(16.dp))

    if (!rememberDeferredOsmMapCreation()) {
        OsmMapPlaceholder(modifier = mapModifier)
        return
    }

    val mapView = rememberEditorMapView(context)
    bindMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    val viewportPoints = geoPoints + markers.map(RouteSketchMarker::point)
    val viewportKey = remember(viewportPoints, focusedPoint) {
        viewportKeyForPoints(viewportPoints, focusedPoint)
    }
    val lastViewportKey = remember { mutableStateOf<String?>(null) }
    val renderKey = remember(geoPoints, markers, focusedPoint) {
        previewRenderKey(
            geoPoints = geoPoints,
            markers = markers,
            focusedPoint = focusedPoint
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

            if (geoPoints.size > 1) {
                val polyline = Polyline().apply {
                    setPoints(geoPoints.map { point -> OsmGeoPoint(point.latitude, point.longitude) })
                    outlinePaint.color = android.graphics.Color.BLUE
                    outlinePaint.strokeWidth = 8f
                }
                view.overlays.add(polyline)
            }

            markers.forEachIndexed { index, markerData ->
                val marker = Marker(view).apply {
                    position = OsmGeoPoint(markerData.point.latitude, markerData.point.longitude)
                    title = "Точка ${index + 1}"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setTintedDefaultIcon(
                        when {
                            markerData.isSelected -> android.graphics.Color.rgb(0, 95, 204)
                            markerData.status == com.example.myapplication.model.WeatherConditionStatus.FAVORABLE ->
                                android.graphics.Color.rgb(24, 104, 43)
                            markerData.status == com.example.myapplication.model.WeatherConditionStatus.ATTENTION ->
                                android.graphics.Color.rgb(255, 165, 0)
                            markerData.status == com.example.myapplication.model.WeatherConditionStatus.DANGEROUS ->
                                android.graphics.Color.RED
                            else -> android.graphics.Color.DKGRAY
                        }
                    )
                }
                view.overlays.add(marker)
            }

            fitMapToPoints(
                view = view,
                geoPoints = viewportPoints,
                focusedPoint = focusedPoint,
                viewportKey = viewportKey,
                lastViewportKey = lastViewportKey
            )
        }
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

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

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
fun WaypointPickerMap(
    point: GeoPoint?,
    routeGeometry: List<GeoPoint>,
    referencePoints: List<GeoPoint>,
    onPickPoint: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPickPoint = rememberUpdatedState(onPickPoint)

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val mapModifier = modifier
        .fillMaxWidth()
        .height(260.dp)
        .clip(RoundedCornerShape(16.dp))

    if (!rememberDeferredOsmMapCreation()) {
        OsmMapPlaceholder(modifier = mapModifier)
        return
    }

    val mapView = rememberEditorMapView(context)
    bindMapLifecycle(mapView = mapView, lifecycleOwner = lifecycleOwner)
    val viewportPoints = routeGeometry + referencePoints + listOfNotNull(point)
    val viewportKey = remember(viewportPoints, point) {
        viewportKeyForPoints(viewportPoints, point)
    }
    val lastViewportKey = remember { mutableStateOf<String?>(null) }
    val lastRenderKey = remember { mutableStateOf<String?>(null) }

    AndroidView(
        factory = { mapView },
        modifier = mapModifier,
        update = { view ->
            if (lastRenderKey.value == viewportKey) return@AndroidView
            lastRenderKey.value = viewportKey
            view.overlays.clear()
            val eventsOverlay = MapEventsOverlay(
                object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: OsmGeoPoint?): Boolean {
                        if (p == null) return false
                        latestOnPickPoint.value(GeoPoint(p.latitude, p.longitude))
                        return true
                    }

                    override fun longPressHelper(p: OsmGeoPoint?): Boolean = false
                }
            )
            view.overlays.add(0, eventsOverlay)

            if (routeGeometry.size > 1) {
                val polyline = Polyline().apply {
                    setPoints(routeGeometry.map { routePoint ->
                        OsmGeoPoint(routePoint.latitude, routePoint.longitude)
                    })
                    outlinePaint.color = android.graphics.Color.BLUE
                    outlinePaint.strokeWidth = 8f
                }
                view.overlays.add(polyline)
            }

            referencePoints.forEachIndexed { index, referencePoint ->
                val referenceMarker = Marker(view).apply {
                    position = OsmGeoPoint(referencePoint.latitude, referencePoint.longitude)
                    title = "Точка маршрута ${index + 1}"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setTintedDefaultIcon(android.graphics.Color.DKGRAY)
                }
                view.overlays.add(referenceMarker)
            }

            if (point != null) {
                val marker = Marker(view).apply {
                    position = OsmGeoPoint(point.latitude, point.longitude)
                    title = "Ключевая точка"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setDraggable(true)
                    setTintedDefaultIcon(android.graphics.Color.rgb(0, 95, 204))
                    setOnMarkerDragListener(
                        object : Marker.OnMarkerDragListener {
                            override fun onMarkerDrag(marker: Marker) = Unit

                            override fun onMarkerDragEnd(marker: Marker) {
                                val newPosition = marker.position
                                latestOnPickPoint.value(
                                    GeoPoint(
                                        latitude = newPosition.latitude,
                                        longitude = newPosition.longitude
                                    )
                                )
                            }

                            override fun onMarkerDragStart(marker: Marker) = Unit
                        }
                    )
                }
                view.overlays.add(marker)
            }

            fitMapToPoints(
                view = view,
                geoPoints = viewportPoints,
                focusedPoint = point,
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
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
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

private fun previewRenderKey(
    geoPoints: List<GeoPoint>,
    markers: List<RouteSketchMarker>,
    focusedPoint: GeoPoint?
): String = buildString {
    append(viewportKeyForPoints(geoPoints, focusedPoint))
    markers.forEach { marker ->
        append("marker=")
            .append(marker.point.latitude)
            .append(',')
            .append(marker.point.longitude)
            .append(':')
            .append(marker.status?.name)
            .append(':')
            .append(marker.isSelected)
            .append(';')
    }
}
