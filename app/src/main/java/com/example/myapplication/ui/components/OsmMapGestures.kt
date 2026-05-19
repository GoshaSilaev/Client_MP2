package com.example.myapplication.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.osmdroid.config.Configuration
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.views.MapView
import java.io.File

private const val OFFLINE_TILE_CACHE_MAX_BYTES = 300L * 1024L * 1024L
private const val OFFLINE_TILE_CACHE_TRIM_BYTES = 260L * 1024L * 1024L
private const val OSM_MAP_CREATION_DELAY_MS = 650L

@SuppressLint("ClickableViewAccessibility")
internal fun MapView.installMapGestureParentInterceptor() {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.requestParentTouchInterception(disallow = true)
            }

            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_POINTER_UP -> {
                view.requestParentTouchInterception(disallow = true)
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                view.requestParentTouchInterception(disallow = false)
            }
        }
        false
    }
}

private fun View.requestParentTouchInterception(disallow: Boolean) {
    var currentParent = parent
    while (currentParent != null) {
        currentParent.requestDisallowInterceptTouchEvent(disallow)
        currentParent = currentParent.parent
    }
}

@Composable
internal fun rememberDeferredOsmMapCreation(delayMillis: Long = OSM_MAP_CREATION_DELAY_MS): Boolean {
    val shouldCreateMap = remember { mutableStateOf(false) }
    LaunchedEffect(delayMillis) {
        delay(delayMillis)
        withFrameNanos { }
        shouldCreateMap.value = true
    }
    return shouldCreateMap.value
}

@Composable
internal fun OsmMapPlaceholder(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Карта загружается",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun configureOsmDroid(context: Context) {
    if (isOsmDroidConfigured) return
    synchronized(OsmDroidConfigurationLock) {
        if (isOsmDroidConfigured) return
        val appContext = context.applicationContext
        val basePath = File(appContext.filesDir, "osmdroid")
        val tileCachePath = File(basePath, "tiles")
        if (!basePath.exists()) basePath.mkdirs()
        if (!tileCachePath.exists()) tileCachePath.mkdirs()
        Configuration.getInstance().apply {
            userAgentValue = appContext.packageName
            setOsmdroidBasePath(basePath)
            setOsmdroidTileCache(tileCachePath)
            setTileFileSystemCacheMaxBytes(OFFLINE_TILE_CACHE_MAX_BYTES)
            setTileFileSystemCacheTrimBytes(OFFLINE_TILE_CACHE_TRIM_BYTES)
            setMapViewRecyclerFriendly(true)
            setTileDownloadThreads(2)
            setTileFileSystemThreads(2)
            setTileDownloadMaxQueueSize(64)
            setTileFileSystemMaxQueueSize(64)
            setCacheMapTileCount(128)
            setCacheMapTileOvershoot(16)
        }
        isOsmDroidConfigured = true
    }
}

internal fun MapView.preferOfflineTileCache() {
    (tileProvider as? MapTileProviderBasic)?.setOfflineFirst(true)
}

internal fun MapView.reloadTilesFromOfflineCache() {
    tileProvider.clearTileCache()
    postInvalidate()
}

@Volatile
private var isOsmDroidConfigured = false

private object OsmDroidConfigurationLock
