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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.osmdroid.config.Configuration
import kotlinx.coroutines.delay
import org.osmdroid.views.MapView
import kotlin.math.abs

@SuppressLint("ClickableViewAccessibility")
internal fun MapView.installMapGestureParentInterceptor() {
    var startX = 0f
    var startY = 0f
    var isMapGesture = false

    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                isMapGesture = false
                view.requestParentTouchInterception(disallow = false)
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.x - startX)
                val dy = abs(event.y - startY)
                if (event.pointerCount > 1 || isMapGesture || dx > dy * 1.2f) {
                    isMapGesture = true
                    view.requestParentTouchInterception(disallow = true)
                } else {
                    view.requestParentTouchInterception(disallow = false)
                }
            }

            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_POINTER_UP -> {
                isMapGesture = true
                view.requestParentTouchInterception(disallow = true)
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                isMapGesture = false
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
internal fun rememberDeferredOsmMapCreation(): Boolean {
    val shouldCreateMap = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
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
