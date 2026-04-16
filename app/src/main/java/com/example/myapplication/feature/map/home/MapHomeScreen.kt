package com.example.myapplication.feature.map.home

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.feature.routes.RouteListItem
import com.example.myapplication.feature.routes.WaypointMapMarker
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.MetricBadge
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.SecondaryActionButton
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.theme.MyApplicationTheme
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapHomeScreen(
    uiState: MapHomeUiState,
    onRetry: () -> Unit,
    onCreateRoute: () -> Unit,
    onOpenSavedRoutes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccountStub: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onClearWaypointFocus: () -> Unit,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit,
    onCreatedRouteNavigationHandled: () -> Unit
) {
    val createdRouteId = when (uiState) {
        is MapHomeUiState.Content -> uiState.createdRouteId
        is MapHomeUiState.Empty -> uiState.createdRouteId
        else -> null
    }

    LaunchedEffect(createdRouteId) {
        if (createdRouteId != null) {
            onOpenRouteEdit(createdRouteId)
            onCreatedRouteNavigationHandled()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карта маршрутов") },
                actions = {
                    TextButton(onClick = onOpenAccountStub) { Text("Аккаунт") }
                    TextButton(onClick = onOpenSettings) { Text("Настройки") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            MapHomeUiState.Loading -> {
                AppEmptyState(
                    title = "Главный экран загружается",
                    message = "Поднимаем локальную сессию, маршруты и сохраненные прогнозы.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is MapHomeUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть карту",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is MapHomeUiState.Empty -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OsmMapView(
                        route = null,
                        waypoints = emptyList(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success
                        )
                    }
                    AppMessageCard(
                        message = "Пользователь: ${uiState.userEmail}. Данные сохраняются локально и доступны после перезапуска.",
                        tone = MessageTone.Neutral
                    )
                    Button(
                        onClick = onCreateRoute,
                        enabled = !uiState.isCreatingRoute,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.isCreatingRoute) "Создание..." else "Создать маршрут")
                    }
                    SecondaryActionButton(
                        text = "Открыть сохраненные маршруты",
                        onClick = onOpenSavedRoutes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            is MapHomeUiState.Content -> {
                val selected = uiState.routes.firstOrNull { it.route.id == uiState.selectedRouteId }
                    ?: uiState.routes.first()
                val focusedWaypoint = selected.waypoints.firstOrNull { waypoint ->
                    waypoint.id == uiState.focusedWaypointId
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    OsmMapView(
                        route = selected.route,
                        waypoints = selected.waypoints,
                        focusedWaypointId = uiState.focusedWaypointId,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )

                    if (focusedWaypoint != null) {
                        AppMessageCard(
                            message = "Фокус на точке: ${focusedWaypoint.title}. Можно вернуться к обзору всего маршрута.",
                            tone = MessageTone.Info,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 8.dp)
                        )
                        SecondaryActionButton(
                            text = "Показать весь маршрут",
                            onClick = onClearWaypointFocus,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 8.dp)
                        )
                    }
                    AppMessageCard(
                        message = "Пользователь: ${uiState.userEmail}. Экран уже разделяет выбор маршрута, детали и прогноз, так что backend можно подключить без редизайна.",
                        tone = MessageTone.Neutral,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp)
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreateRoute,
                            enabled = !uiState.isCreatingRoute,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (uiState.isCreatingRoute) "Создание..." else "Создать")
                        }
                        SecondaryActionButton(
                            text = "Сохраненные",
                            onClick = onOpenSavedRoutes,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    QuickActions(
                        routeId = selected.route.id,
                        onOpenRouteDetails = onOpenRouteDetails,
                        onOpenRouteEdit = onOpenRouteEdit,
                        onOpenWaypoints = onOpenWaypoints,
                        onOpenRouteForecast = onOpenRouteForecast
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = uiState.routes,
                            key = { item -> item.route.id }
                        ) { item ->
                            RouteCompactCard(
                                item = item,
                                isSelected = item.route.id == selected.route.id,
                                onSelect = { onSelectRoute(item.route.id) },
                                onOpen = { onOpenRouteDetails(item.route.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActions(
    routeId: String,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit
) {
    AppSectionCard(
        title = "Быстрые действия",
        subtitle = "Редактирование, список точек и прогноз уже разнесены по отдельным сценариям."
    ) {
        Button(
            onClick = { onOpenRouteEdit(routeId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Редактировать маршрут")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryActionButton(
                text = "Ключевые точки",
                onClick = { onOpenWaypoints(routeId) },
                modifier = Modifier.weight(1f)
            )
            SecondaryActionButton(
                text = "Прогноз",
                onClick = { onOpenRouteForecast(routeId) },
                modifier = Modifier.weight(1f)
            )
        }
        TextButton(
            onClick = { onOpenRouteDetails(routeId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Открыть карточку маршрута")
        }
    }
}

@Composable
private fun RouteCompactCard(
    item: RouteListItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit
) {
    AppSectionCard(
        title = item.route.routeName,
        subtitle = "${item.route.routeType.displayLabel()} · ${formatDistanceKm(item.route.totalDistance)} · точек: ${item.waypointCount}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricBadge(if (isSelected) "Выбран на карте" else "Доступен")
            MetricBadge(if (item.isPendingSync) "Ждет sync" else "Синхронизирован")
            MetricBadge("${item.route.geometry.size} гео")
            if (item.isWeatherStale) {
                MetricBadge("Прогноз устарел")
            }
        }
        if (item.weatherStatus != null) {
            WeatherStatusBadge(status = item.weatherStatus, includePrefix = true)
        } else {
            MetricBadge("Нет прогноза")
        }
        if (!item.weatherSummary.isNullOrBlank()) {
            Text(
                text = "Сводка: ${item.weatherSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Маршрут готов к открытию карточки, редактированию и прогнозу.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onSelect) {
                Text(if (isSelected) "Выбран" else "Выбрать")
            }
            Text(
                text = if (isSelected) "Основной маршрут для карты" else "Можно быстро переключить на карту",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpen) { Text("Открыть") }
        }
    }
}

@Composable
fun OsmMapView(
    route: Route?,
    waypoints: List<WaypointMapMarker>,
    focusedWaypointId: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Initialize osmdroid configuration
    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    // Location permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Could handle granted/denied here
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(12.0)

            // Setup my location overlay
            val myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), this)
            myLocationOverlay.enableMyLocation()
            overlays.add(myLocationOverlay)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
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
            // Clear existing custom overlays (except my location which is at index 0)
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

            waypoints.forEach { wp ->
                val marker = Marker(view).apply {
                    position = org.osmdroid.util.GeoPoint(wp.latitude, wp.longitude)
                    title = wp.title
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    // Customize icon based on status
                    val color = when (wp.status) {
                        WeatherConditionStatus.FAVORABLE -> android.graphics.Color.GREEN
                        WeatherConditionStatus.ATTENTION -> android.graphics.Color.rgb(255, 165, 0) // Orange
                        WeatherConditionStatus.DANGEROUS -> android.graphics.Color.RED
                        else -> android.graphics.Color.GRAY
                    }
                    // A simple way to tint the default marker:
                    icon.setTint(color)
                }
                view.overlays.add(marker)

                if (wp.latitude < minLat) minLat = wp.latitude
                if (wp.latitude > maxLat) maxLat = wp.latitude
                if (wp.longitude < minLon) minLon = wp.longitude
                if (wp.longitude > maxLon) maxLon = wp.longitude
                hasPoints = true
            }

            val focusedWaypoint = waypoints.firstOrNull { waypoint -> waypoint.id == focusedWaypointId }

            if (focusedWaypoint != null) {
                view.controller.setZoom(15.5)
                view.controller.animateTo(
                    org.osmdroid.util.GeoPoint(
                        focusedWaypoint.latitude,
                        focusedWaypoint.longitude
                    )
                )
            } else if (hasPoints) {
                val boundingBox = BoundingBox(maxLat, maxLon, minLat, minLon)
                // Add some padding to the bounding box
                view.post {
                    view.zoomToBoundingBox(boundingBox, true, 100)
                }
            } else {
                // If no route/points, fallback to a default location (e.g., St. Petersburg)
                view.controller.setCenter(org.osmdroid.util.GeoPoint(59.9386, 30.3141))
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun MapHomePreview() {
    MyApplicationTheme {
        MapHomeScreen(
            uiState = MapHomeUiState.Content(
                userEmail = "demo@route.app",
                routes = listOf(
                    RouteListItem(
                        route = Route(
                            id = "route-1",
                            userId = "u1",
                            routeName = "Карельский трек",
                            totalDistance = 12.7,
                            routeType = RouteType.HIKING,
                            createdAt = 0L,
                            updatedAt = 0L
                        ),
                        waypointCount = 3,
                        isPendingSync = true,
                        weatherStatus = WeatherConditionStatus.ATTENTION,
                        weatherSummary = "Часть точек с устаревшим прогнозом",
                        isWeatherStale = true
                    )
                ),
                selectedRouteId = "route-1"
            ),
            onRetry = {},
            onCreateRoute = {},
            onOpenSavedRoutes = {},
            onOpenSettings = {},
            onOpenAccountStub = {},
            onSelectRoute = {},
            onClearWaypointFocus = {},
            onOpenRouteDetails = {},
            onOpenRouteEdit = {},
            onOpenWaypoints = {},
            onOpenRouteForecast = {},
            onCreatedRouteNavigationHandled = {}
        )
    }
}
