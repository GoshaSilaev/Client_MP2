package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

data class OsmRouteMarker(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val status: WeatherConditionStatus?
)

@Composable
fun OsmRouteMap(
    route: Route?,
    routeGeometry: List<GeoPoint> = route?.geometry.orEmpty(),
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String? = null,
    onMarkerClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMarkerClick = rememberUpdatedState(onMarkerClick)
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
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            installMapGestureParentInterceptor()
            controller.setZoom(12.0)
        }
    }
    val viewportKey = remember(route, routeGeometry, markers, focusedMarkerId) {
        routeViewportKey(
            routeId = route?.id,
            routeGeometry = routeGeometry,
            markers = markers,
            focusedMarkerId = focusedMarkerId
        )
    }
    val lastViewportKey = remember { mutableStateOf<String?>(null) }
    val lastRenderKey = remember { mutableStateOf<String?>(null) }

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

    AndroidView(
        factory = { mapView },
        modifier = mapModifier,
        update = { view ->
            if (lastRenderKey.value == viewportKey) return@AndroidView
            lastRenderKey.value = viewportKey
            renderRouteMap(
                view = view,
                routeGeometry = routeGeometry,
                markers = markers,
                focusedMarkerId = focusedMarkerId,
                onMarkerClick = { markerId -> latestOnMarkerClick.value(markerId) }
            )
            fitRouteViewport(
                view = view,
                routeGeometry = routeGeometry,
                markers = markers,
                focusedMarkerId = focusedMarkerId,
                viewportKey = viewportKey,
                lastViewportKey = lastViewportKey
            )
        }
    )
}

private fun renderRouteMap(
    view: MapView,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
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

    markers.forEach { markerData ->
        view.overlays.add(
            Marker(view).apply {
                position = OsmGeoPoint(markerData.latitude, markerData.longitude)
                title = markerData.title
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setWeatherMarkerIcon(
                    context = view.context,
                    status = markerData.status,
                    isFocused = markerData.id == focusedMarkerId
                )
                setOnMarkerClickListener { _, _ ->
                    onMarkerClick(markerData.id)
                    true
                }
            }
        )
    }
}

private fun fitRouteViewport(
    view: MapView,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?,
    viewportKey: String,
    lastViewportKey: androidx.compose.runtime.MutableState<String?>
) {
    if (lastViewportKey.value == viewportKey) return
    lastViewportKey.value = viewportKey

    val focusedMarker = markers.firstOrNull { marker -> marker.id == focusedMarkerId }
    if (focusedMarker != null) {
        view.controller.setZoom(15.5)
        view.controller.setCenter(OsmGeoPoint(focusedMarker.latitude, focusedMarker.longitude))
        return
    }

    val points = routeGeometry + markers.map { marker ->
        GeoPoint(marker.latitude, marker.longitude)
    }
    when {
        points.isEmpty() -> {
            view.controller.setZoom(12.0)
            view.controller.setCenter(OsmGeoPoint(59.9386, 30.3141))
        }

        points.size == 1 -> {
            val point = points.first()
            view.controller.setZoom(13.5)
            view.controller.setCenter(point.toOsmPoint())
        }

        else -> {
            val boundingBox = BoundingBox(
                points.maxOf { point -> point.latitude },
                points.maxOf { point -> point.longitude },
                points.minOf { point -> point.latitude },
                points.minOf { point -> point.longitude }
            )
            view.post {
                if (view.isAttachedToWindow) {
                    view.zoomToBoundingBox(boundingBox, false, 100)
                }
            }
        }
    }
}

private fun routeViewportKey(
    routeId: String?,
    routeGeometry: List<GeoPoint>,
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String?
): String = buildString {
    append("route=").append(routeId).append(';')
    append("focus=").append(focusedMarkerId).append(';')
    routeGeometry.forEach { point ->
        append(point.latitude).append(',').append(point.longitude).append(';')
    }
    markers.forEach { marker ->
        append(marker.id).append(':')
            .append(marker.latitude).append(',')
            .append(marker.longitude).append(':')
            .append(marker.status?.name).append(':')
            .append(marker.title)
            .append(';')
    }
}

private fun GeoPoint.toOsmPoint(): OsmGeoPoint = OsmGeoPoint(latitude, longitude)
