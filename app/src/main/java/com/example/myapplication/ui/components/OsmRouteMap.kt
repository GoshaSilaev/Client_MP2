package com.example.myapplication.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.DashPathEffect
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private const val ROUTE_MAP_BOUNDS_PADDING = 100
private const val ROUTE_MAP_MAX_BOUNDING_ZOOM = 16.0
private const val ROUTE_MAP_VIEWPORT_RETRY_DELAY_MS = 50L
private const val ROUTE_MAP_VIEWPORT_RETRY_LIMIT = 10
private const val ROUTE_MAP_USER_LOCATION_ZOOM = 15.5
private const val MAX_SAVED_ROUTE_VIEWPORTS = 12

data class OsmRouteMarker(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val status: WeatherConditionStatus?,
    val isForecastOutdated: Boolean = false
)

@Composable
fun rememberOsmRouteMapViewportState(): OsmRouteMapViewportState {
    return remember { OsmRouteMapViewportState() }
}

class OsmRouteMapViewportState internal constructor() {
    private val snapshots = object : java.util.LinkedHashMap<Long, ViewportSnapshot>(
        MAX_SAVED_ROUTE_VIEWPORTS,
        0.75f,
        true
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ViewportSnapshot>?): Boolean {
            return size > MAX_SAVED_ROUTE_VIEWPORTS
        }
    }

    internal fun restoreIfAvailable(view: MapView, contentKey: Long): Boolean {
        val snapshot = snapshots[contentKey] ?: return false
        if (!snapshot.center.isValidMapPoint() || !snapshot.zoom.isFinite()) return false
        return runCatching {
            view.controller.setZoom(snapshot.zoom)
            view.controller.setCenter(snapshot.center.toOsmPoint())
            view.invalidate()
        }.isSuccess
    }

    internal fun save(view: MapView, contentKey: Long) {
        if (view.width <= 0 || view.height <= 0) return
        val mapCenter = view.mapCenter ?: return
        val center = GeoPoint(
            latitude = mapCenter.latitude,
            longitude = mapCenter.longitude
        )
        if (!center.isValidMapPoint() || !view.zoomLevelDouble.isFinite()) return
        snapshots[contentKey] = ViewportSnapshot(
            center = center,
            zoom = view.zoomLevelDouble
        )
    }

    private data class ViewportSnapshot(
        val center: GeoPoint,
        val zoom: Double
    )
}

@Composable
fun OsmRouteMap(
    route: Route?,
    markers: List<OsmRouteMarker>,
    modifier: Modifier = Modifier,
    routeGeometry: List<GeoPoint> = route?.geometry.orEmpty(),
    focusedMarkerId: String? = null,
    onMarkerClick: (String) -> Unit = {},
    viewportState: OsmRouteMapViewportState = rememberOsmRouteMapViewportState()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMarkerClick = rememberUpdatedState(onMarkerClick)
    val userLocation = remember { mutableStateOf<GeoPoint?>(null) }
    var locationWatchVersion by remember { mutableIntStateOf(0) }
    var pendingCenterOnUser by remember { mutableStateOf(false) }
    configureOsmDroid(context)

    val mapModifier = modifier
        .fillMaxWidth()
        .height(300.dp)
        .clip(RoundedCornerShape(12.dp))

    if (!rememberDeferredOsmMapCreation()) {
        OsmMapPlaceholder(modifier = mapModifier)
        return
    }

    val mapView = remember(context) {
        configureOsmDroid(context)
        MapView(context).apply {
            setTileSource(RoutePlannerTileSource)
            preferOfflineTileCache()
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            setMaxZoomLevel(19.0)
            controller.setZoom(12.0)
            controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
        }
    }
    val mapRouteGeometry = remember(routeGeometry) {
        routeGeometry.filter { point -> point.isValidMapPoint() }
    }
    val mapMarkers = remember(markers) {
        markers.filter { marker -> marker.isValidMapMarker() }
    }
    val mapUserLocation = userLocation.value?.takeIf { point -> point.isValidMapPoint() }
    val renderKey = remember(route, mapRouteGeometry, mapMarkers, focusedMarkerId, mapUserLocation) {
        routeRenderKey(
            routeId = route?.id,
            routeGeometry = mapRouteGeometry,
            markers = mapMarkers,
            focusedMarkerId = focusedMarkerId,
            userLocation = mapUserLocation
        )
    }
    val viewportKey = remember(route, mapRouteGeometry, mapMarkers, focusedMarkerId, mapUserLocation) {
        routeViewportKey(
            routeId = route?.id,
            routeGeometry = mapRouteGeometry,
            markers = mapMarkers,
            focusedMarkerId = focusedMarkerId,
            userLocation = mapUserLocation.takeIf {
                mapRouteGeometry.isEmpty() && mapMarkers.isEmpty()
            }
        )
    }
    val viewportStateKey = remember(viewportKey) { viewportKey.stateFingerprint() }
    val latestViewportStateKey = rememberUpdatedState(viewportStateKey)
    val lastViewportKey = remember { mutableStateOf<RouteMapViewportKey?>(null) }
    val lastRenderKey = remember { mutableStateOf<RouteMapRenderKey?>(null) }
    val locationSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        locationWatchVersion += 1
        pendingCenterOnUser = true
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { granted -> granted }) {
            pendingCenterOnUser = true
            if (isLocationEnabled(context)) {
                locationWatchVersion += 1
            } else {
                Toast.makeText(context, "Включи геолокацию.", Toast.LENGTH_SHORT).show()
                locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        } else {
            pendingCenterOnUser = false
            Toast.makeText(context, "Разреши доступ к геолокации.", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestCenterOnUserLocation() {
        pendingCenterOnUser = true
        when {
            !hasLocationAccess(context) -> permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )

            !isLocationEnabled(context) -> {
                Toast.makeText(context, "Включи геолокацию.", Toast.LENGTH_SHORT).show()
                locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }

            else -> locationWatchVersion += 1
        }
    }

    DisposableEffect(lifecycleOwner, mapView, viewportState) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            runCatching { viewportState.save(mapView, latestViewportStateKey.value) }
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mapView.onPause()
                mapView.overlays.clear()
                mapView.invalidate()
                mapView.onDetach()
            }
        }
    }

    DisposableEffect(mapView, viewportState, viewportStateKey) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                runCatching { viewportState.save(mapView, viewportStateKey) }
                return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                runCatching { viewportState.save(mapView, viewportStateKey) }
                return false
            }
        }
        mapView.addMapListener(listener)
        onDispose {
            runCatching { viewportState.save(mapView, viewportStateKey) }
            runCatching { mapView.removeMapListener(listener) }
        }
    }

    ObserveUserLocation(
        context = context,
        userLocation = userLocation,
        refreshKey = locationWatchVersion
    )

    LaunchedEffect(
        pendingCenterOnUser,
        locationWatchVersion,
        mapUserLocation,
        viewportStateKey
    ) {
        if (!pendingCenterOnUser) return@LaunchedEffect
        if (!hasLocationAccess(context)) return@LaunchedEffect
        if (!isLocationEnabled(context)) return@LaunchedEffect
        val point = mapUserLocation ?: currentUserLocation(context)?.takeIf { it.isValidMapPoint() }
        if (point != null) {
            userLocation.value = point
            centerMapOnUserLocation(
                view = mapView,
                point = point,
                viewportState = viewportState,
                viewportStateKey = viewportStateKey
            )
            pendingCenterOnUser = false
        }
    }

    Box(modifier = mapModifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                if (lastRenderKey.value != renderKey) {
                    lastRenderKey.value = renderKey
                    runCatching {
                        renderRouteMap(
                            view = view,
                            routeGeometry = mapRouteGeometry,
                            markers = mapMarkers,
                            focusedMarkerId = focusedMarkerId,
                            userLocation = mapUserLocation,
                            onMarkerClick = { markerId -> latestOnMarkerClick.value(markerId) }
                        )
                    }.onFailure {
                        lastRenderKey.value = null
                        runCatching { view.overlays.clear() }
                    }
                }
                fitRouteViewport(
                    view = view,
                    routeGeometry = mapRouteGeometry,
                    markers = mapMarkers,
                    focusedMarkerId = focusedMarkerId,
                    userLocation = mapUserLocation,
                    viewportKey = viewportKey,
                    viewportState = viewportState,
                    viewportStateKey = viewportStateKey,
                    lastViewportKey = lastViewportKey
                )
            }
        )
        MapLocationControl(
            onClick = ::requestCenterOnUserLocation,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        )
    }
}

private fun renderRouteMap(
    view: MapView,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
    userLocation: GeoPoint?,
    onMarkerClick: (String) -> Unit
) {
    view.overlays.clear()

    if (routeGeometry.size > 1) {
        view.overlays.add(
            Polyline().apply {
                setPoints(routeGeometry.map { point -> point.toOsmPoint() })
                outlinePaint.color = android.graphics.Color.BLUE
                outlinePaint.strokeWidth = 8f
            }
        )
    }

    val continuation = buildUserContinuation(userLocation, routeGeometry)
    if (continuation.size > 1) {
        view.overlays.add(
            Polyline().apply {
                setPoints(continuation.map { point -> point.toOsmPoint() })
                outlinePaint.color = Color.rgb(0, 120, 80)
                outlinePaint.strokeWidth = 7f
                outlinePaint.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
            }
        )
    }

    if (userLocation != null) {
        view.overlays.add(
            Marker(view).apply {
                position = userLocation.toOsmPoint()
                title = "Вы здесь"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setUserLocationArrowIcon(context = view.context)
            }
        )
    }

    markers.forEach { markerData ->
        view.overlays.add(
            Marker(view).apply {
                position = OsmGeoPoint(markerData.latitude, markerData.longitude)
                title = markerData.title
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setWeatherMarkerIcon(
                    context = view.context,
                    status = markerData.status,
                    isFocused = markerData.id == focusedMarkerId,
                    isOutdated = markerData.isForecastOutdated
                )
                setOnMarkerClickListener { _, _ ->
                    onMarkerClick(markerData.id)
                    true
                }
            }
        )
    }
}

@Composable
private fun MapLocationControl(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        tonalElevation = 2.dp
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "Перейти к текущему местоположению" }
        ) {
            LocationTargetGlyph(color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LocationTargetGlyph(color: ComposeColor) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.32f
        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = color,
            radius = 3.2f,
            center = center
        )
        drawLine(
            color = color,
            start = Offset(center.x, 0f),
            end = Offset(center.x, center.y - radius - 2f),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(center.x, center.y + radius + 2f),
            end = Offset(center.x, size.height),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(0f, center.y),
            end = Offset(center.x - radius - 2f, center.y),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(center.x + radius + 2f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }
}

private fun centerMapOnUserLocation(
    view: MapView,
    point: GeoPoint,
    viewportState: OsmRouteMapViewportState,
    viewportStateKey: Long
) {
    runCatching {
        val currentZoom = view.zoomLevelDouble.takeIf { zoom -> zoom.isFinite() } ?: ROUTE_MAP_USER_LOCATION_ZOOM
        val targetZoom = maxOf(currentZoom, ROUTE_MAP_USER_LOCATION_ZOOM)
            .coerceAtMost(view.maxZoomLevel)
        view.controller.setZoom(targetZoom)
        view.controller.setCenter(point.toOsmPoint())
        view.invalidate()
        viewportState.save(view, viewportStateKey)
    }
}

private fun fitRouteViewport(
    view: MapView,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
    userLocation: GeoPoint?,
    viewportKey: RouteMapViewportKey,
    viewportState: OsmRouteMapViewportState,
    viewportStateKey: Long,
    lastViewportKey: androidx.compose.runtime.MutableState<RouteMapViewportKey?>
) {
    if (lastViewportKey.value == viewportKey) return
    if (viewportState.restoreIfAvailable(view, viewportStateKey)) {
        lastViewportKey.value = viewportKey
        return
    }

    val focusedMarker = markers.firstOrNull { marker -> marker.id == focusedMarkerId }
    if (focusedMarker != null) {
        val applied = runCatching {
            view.controller.setZoom(15.5)
            view.controller.setCenter(focusedMarker.toGeoPoint().toOsmPoint())
            view.invalidate()
        }.isSuccess
        if (!applied) {
            lastViewportKey.value = null
            return
        }
        lastViewportKey.value = viewportKey
        runCatching { viewportState.save(view, viewportStateKey) }
        return
    }

    val routePoints = routeGeometry + markers.map { marker ->
        GeoPoint(marker.latitude, marker.longitude)
    }
    val points = routePoints.ifEmpty { listOfNotNull(userLocation) }
    when {
        points.isEmpty() -> {
            runCatching {
                view.controller.setZoom(12.0)
                view.controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
                view.invalidate()
            }.onFailure {
                lastViewportKey.value = null
                return
            }
            lastViewportKey.value = viewportKey
            runCatching { viewportState.save(view, viewportStateKey) }
        }

        points.size == 1 -> {
            val point = points.first()
            runCatching {
                view.controller.setZoom(13.5)
                view.controller.setCenter(point.toOsmPoint())
                view.invalidate()
            }.onFailure {
                lastViewportKey.value = null
                return
            }
            lastViewportKey.value = viewportKey
            runCatching { viewportState.save(view, viewportStateKey) }
        }

        else -> {
            val boundingBox = BoundingBox(
                points.maxOf { point -> point.latitude },
                points.maxOf { point -> point.longitude },
                points.minOf { point -> point.latitude },
                points.minOf { point -> point.longitude }
            )
            lastViewportKey.value = viewportKey
            zoomToBoundingBoxWhenReady(
                view = view,
                boundingBox = boundingBox,
                viewportKey = viewportKey,
                viewportState = viewportState,
                viewportStateKey = viewportStateKey,
                lastViewportKey = lastViewportKey
            )
        }
    }
}

private fun zoomToBoundingBoxWhenReady(
    view: MapView,
    boundingBox: BoundingBox,
    viewportKey: RouteMapViewportKey,
    viewportState: OsmRouteMapViewportState,
    viewportStateKey: Long,
    lastViewportKey: MutableState<RouteMapViewportKey?>,
    attempt: Int = 0
) {
    if (lastViewportKey.value != viewportKey) return
    val canZoom = view.isAttachedToWindow && view.width > 0 && view.height > 0
    if (canZoom) {
        runCatching {
            view.zoomToBoundingBox(boundingBox, false, ROUTE_MAP_BOUNDS_PADDING)
            if (view.zoomLevelDouble > ROUTE_MAP_MAX_BOUNDING_ZOOM) {
                view.controller.setZoom(ROUTE_MAP_MAX_BOUNDING_ZOOM)
            }
            viewportState.save(view, viewportStateKey)
            view.invalidate()
        }.onFailure {
            lastViewportKey.value = null
        }
        return
    }

    if (!view.isAttachedToWindow && attempt > 0) return
    if (attempt >= ROUTE_MAP_VIEWPORT_RETRY_LIMIT) {
        lastViewportKey.value = null
        return
    }

    view.postDelayed(
        {
            zoomToBoundingBoxWhenReady(
                view = view,
                boundingBox = boundingBox,
                viewportKey = viewportKey,
                viewportState = viewportState,
                viewportStateKey = viewportStateKey,
                lastViewportKey = lastViewportKey,
                attempt = attempt + 1
            )
        },
        ROUTE_MAP_VIEWPORT_RETRY_DELAY_MS
    )
}

private fun routeRenderKey(
    routeId: String?,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
    userLocation: GeoPoint?
): RouteMapRenderKey {
    return RouteMapRenderKey(
        routeId = routeId,
        routePointCount = routeGeometry.size,
        routeGeometryFingerprint = routeGeometry.pointFingerprint(),
        markerCount = markers.size,
        markerFingerprint = markers.markerFingerprint(includeTitlesAndStatus = true),
        focusedMarkerId = focusedMarkerId,
        userLocationFingerprint = userLocation?.pointFingerprint()
    )
}

private fun routeViewportKey(
    routeId: String?,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
    userLocation: GeoPoint?
): RouteMapViewportKey {
    return RouteMapViewportKey(
        routeId = routeId,
        routePointCount = routeGeometry.size,
        routeGeometryFingerprint = routeGeometry.pointFingerprint(),
        markerCount = markers.size,
        markerFingerprint = markers.markerFingerprint(includeTitlesAndStatus = false),
        focusedMarkerId = focusedMarkerId,
        userLocationFingerprint = userLocation?.pointFingerprint()
    )
}

private data class RouteMapRenderKey(
    val routeId: String?,
    val routePointCount: Int,
    val routeGeometryFingerprint: Long,
    val markerCount: Int,
    val markerFingerprint: Long,
    val focusedMarkerId: String?,
    val userLocationFingerprint: Long?
)

private data class RouteMapViewportKey(
    val routeId: String?,
    val routePointCount: Int,
    val routeGeometryFingerprint: Long,
    val markerCount: Int,
    val markerFingerprint: Long,
    val focusedMarkerId: String?,
    val userLocationFingerprint: Long?
)

private fun RouteMapViewportKey.stateFingerprint(): Long {
    var result = 17L
    result = 31L * result + (routeId?.hashCode()?.toLong() ?: 0L)
    result = 31L * result + routePointCount
    result = 31L * result + routeGeometryFingerprint
    result = 31L * result + markerCount
    result = 31L * result + markerFingerprint
    result = 31L * result + (focusedMarkerId?.hashCode()?.toLong() ?: 0L)
    result = 31L * result + (userLocationFingerprint ?: 0L)
    return result
}

private fun List<GeoPoint>.pointFingerprint(): Long {
    var result = 1L
    forEach { point ->
        result = 31L * result + point.pointFingerprint()
    }
    return result
}

private fun GeoPoint.pointFingerprint(): Long {
    var result = java.lang.Double.doubleToLongBits(latitude)
    result = 31L * result + java.lang.Double.doubleToLongBits(longitude)
    return result
}

private fun List<OsmRouteMarker>.markerFingerprint(includeTitlesAndStatus: Boolean): Long {
    var result = 1L
    forEach { marker ->
        result = 31L * result + marker.id.hashCode()
        result = 31L * result + java.lang.Double.doubleToLongBits(marker.latitude)
        result = 31L * result + java.lang.Double.doubleToLongBits(marker.longitude)
        if (includeTitlesAndStatus) {
            result = 31L * result + marker.title.hashCode()
            result = 31L * result + (marker.status?.ordinal ?: -1)
            result = 31L * result + if (marker.isForecastOutdated) 1 else 0
        }
    }
    return result
}

internal fun buildUserContinuation(
    userLocation: GeoPoint?,
    routeGeometry: List<GeoPoint>
): List<GeoPoint> {
    if (userLocation == null || routeGeometry.isEmpty()) return emptyList()
    if (routeGeometry.size == 1) return listOf(userLocation, routeGeometry.first())

    val nearest = routeGeometry
        .zipWithNext()
        .mapIndexed { index, segment ->
            val projected = projectToSegment(
                point = userLocation,
                start = segment.first,
                end = segment.second
            )
            SegmentProjection(
                index = index,
                point = projected,
                distanceSquared = distanceSquared(userLocation, projected)
            )
        }
        .minBy { projection -> projection.distanceSquared }

    return buildList {
        add(userLocation)
        add(nearest.point)
        routeGeometry.drop(nearest.index + 1).forEach { point ->
            if (last().distanceTo(point) > 0.000001) add(point)
        }
    }
}

private fun projectToSegment(
    point: GeoPoint,
    start: GeoPoint,
    end: GeoPoint
): GeoPoint {
    val latitudeScale = kotlin.math.cos(Math.toRadians((start.latitude + end.latitude) / 2.0))
        .coerceAtLeast(0.01)
    val startX = start.longitude * latitudeScale
    val startY = start.latitude
    val endX = end.longitude * latitudeScale
    val endY = end.latitude
    val pointX = point.longitude * latitudeScale
    val pointY = point.latitude
    val dx = endX - startX
    val dy = endY - startY
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0.0) return start
    val fraction = (((pointX - startX) * dx + (pointY - startY) * dy) / lengthSquared)
        .coerceIn(0.0, 1.0)
    return GeoPoint(
        latitude = start.latitude + (end.latitude - start.latitude) * fraction,
        longitude = start.longitude + (end.longitude - start.longitude) * fraction
    )
}

private fun distanceSquared(first: GeoPoint, second: GeoPoint): Double {
    val latitudeScale = kotlin.math.cos(Math.toRadians((first.latitude + second.latitude) / 2.0))
        .coerceAtLeast(0.01)
    val dx = (first.longitude - second.longitude) * latitudeScale
    val dy = first.latitude - second.latitude
    return dx * dx + dy * dy
}

private fun GeoPoint.distanceTo(other: GeoPoint): Double {
    return kotlin.math.sqrt(distanceSquared(this, other))
}

private data class SegmentProjection(
    val index: Int,
    val point: GeoPoint,
    val distanceSquared: Double
)

@SuppressLint("MissingPermission")
@Composable
private fun ObserveUserLocation(
    context: Context,
    userLocation: MutableState<GeoPoint?>,
    refreshKey: Int
) {
    DisposableEffect(context, refreshKey) {
        if (!hasLocationAccess(context)) return@DisposableEffect onDispose { }
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@DisposableEffect onDispose { }
        val provider = LOCATION_PROVIDERS.firstOrNull { providerName ->
            runCatching { locationManager.isProviderEnabled(providerName) }.getOrDefault(false)
        } ?: return@DisposableEffect onDispose { }
        currentUserLocation(context)?.let { point ->
            if (userLocation.value != point) userLocation.value = point
        }
        val listener = LocationListener { location ->
            val point = location.toGeoPoint()
            if (point.isValidMapPoint() && userLocation.value != point) userLocation.value = point
        }
        runCatching {
            locationManager.requestLocationUpdates(
                provider,
                5_000L,
                10f,
                listener,
                Looper.getMainLooper()
            )
        }
        onDispose {
            runCatching { locationManager.removeUpdates(listener) }
        }
    }
}

@SuppressLint("MissingPermission")
private fun currentUserLocation(context: Context): GeoPoint? {
    if (!hasLocationAccess(context)) return null
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return null
    val locations = LOCATION_PROVIDERS
        .filter { provider -> runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false) }
        .mapNotNull { provider -> runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() }
    return locations.maxByOrNull { location -> location.time }?.toGeoPoint()
}

private fun hasLocationAccess(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}

private fun isLocationEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return false
    return LOCATION_PROVIDERS.any { provider ->
        runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
    }
}

private fun Location.toGeoPoint(): GeoPoint {
    return GeoPoint(latitude = latitude, longitude = longitude)
}

private fun GeoPoint.toOsmPoint(): OsmGeoPoint {
    return OsmGeoPoint(
        latitude.coerceIn(-90.0, 90.0),
        longitude.coerceIn(-180.0, 180.0)
    )
}

private fun GeoPoint.isValidMapPoint(): Boolean {
    return latitude.isFinite() &&
        longitude.isFinite() &&
        latitude in -90.0..90.0 &&
        longitude in -180.0..180.0
}

private fun OsmRouteMarker.isValidMapMarker(): Boolean {
    return latitude.isFinite() &&
        longitude.isFinite() &&
        latitude in -90.0..90.0 &&
        longitude in -180.0..180.0
}

private fun OsmRouteMarker.toGeoPoint(): GeoPoint {
    return GeoPoint(latitude = latitude, longitude = longitude)
}

private val LOCATION_PROVIDERS = listOf(
    LocationManager.GPS_PROVIDER,
    LocationManager.NETWORK_PROVIDER,
    LocationManager.PASSIVE_PROVIDER
)
