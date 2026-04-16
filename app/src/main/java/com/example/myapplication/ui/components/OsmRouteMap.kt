package com.example.myapplication.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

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
    markers: List<OsmRouteMarker>,
    focusedMarkerId: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(12.0)

            val myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), this)
            myLocationOverlay.enableMyLocation()
            overlays.add(myLocationOverlay)
        }
    }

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
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(12.dp)),
        update = { view ->
            val locationOverlay = view.overlays.filterIsInstance<MyLocationNewOverlay>().firstOrNull()
            view.overlays.clear()
            if (locationOverlay != null) {
                view.overlays.add(locationOverlay)
            }

            var minLat = 90.0
            var maxLat = -90.0
            var minLon = 180.0
            var maxLon = -180.0
            var hasPoints = false

            if (route != null && route.geometry.isNotEmpty()) {
                val polyline = Polyline().apply {
                    setPoints(route.geometry.map { org.osmdroid.util.GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = android.graphics.Color.BLUE
                    outlinePaint.strokeWidth = 8f
                }
                view.overlays.add(polyline)

                route.geometry.forEach {
                    if (it.latitude < minLat) minLat = it.latitude
                    if (it.latitude > maxLat) maxLat = it.latitude
                    if (it.longitude < minLon) minLon = it.longitude
                    if (it.longitude > maxLon) maxLon = it.longitude
                }
                hasPoints = true
            }

            markers.forEach { markerData ->
                val marker = Marker(view).apply {
                    position = org.osmdroid.util.GeoPoint(markerData.latitude, markerData.longitude)
                    title = markerData.title
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    val color = when (markerData.status) {
                        WeatherConditionStatus.FAVORABLE -> android.graphics.Color.GREEN
                        WeatherConditionStatus.ATTENTION -> android.graphics.Color.rgb(255, 165, 0)
                        WeatherConditionStatus.DANGEROUS -> android.graphics.Color.RED
                        null -> android.graphics.Color.GRAY
                    }
                    setTintedDefaultIcon(color)
                }
                view.overlays.add(marker)

                if (markerData.latitude < minLat) minLat = markerData.latitude
                if (markerData.latitude > maxLat) maxLat = markerData.latitude
                if (markerData.longitude < minLon) minLon = markerData.longitude
                if (markerData.longitude > maxLon) maxLon = markerData.longitude
                hasPoints = true
            }

            val focusedMarker = markers.firstOrNull { marker -> marker.id == focusedMarkerId }
            if (focusedMarker != null) {
                view.controller.setZoom(15.5)
                view.controller.animateTo(
                    org.osmdroid.util.GeoPoint(
                        focusedMarker.latitude,
                        focusedMarker.longitude
                    )
                )
            } else if (hasPoints) {
                val boundingBox = BoundingBox(maxLat, maxLon, minLat, minLon)
                view.post {
                    view.zoomToBoundingBox(boundingBox, true, 100)
                }
            } else {
                view.controller.setCenter(org.osmdroid.util.GeoPoint(59.9386, 30.3141))
            }
        }
    )
}
