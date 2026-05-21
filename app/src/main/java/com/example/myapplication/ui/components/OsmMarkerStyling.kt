package com.example.myapplication.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.example.myapplication.model.WeatherConditionStatus
import org.osmdroid.views.overlay.Marker
import java.util.concurrent.ConcurrentHashMap

fun Marker.setTintedDefaultIcon(
    context: Context,
    color: Int,
    isFocused: Boolean = false,
    isOutdated: Boolean = false
) {
    icon = MapMarkerIconCache
        .mapPin(
            color = color,
            isFocused = isFocused,
            isOutdated = isOutdated
        )
        .toDrawable(context.resources)
}

fun Marker.setWeatherMarkerIcon(
    context: Context,
    status: WeatherConditionStatus?,
    isFocused: Boolean = false,
    isOutdated: Boolean = false
) {
    when (status) {
        WeatherConditionStatus.ATTENTION,
        WeatherConditionStatus.DANGEROUS -> {
            icon = createWeatherAlertIcon(
                context = context,
                status = status,
                isFocused = isFocused,
                isOutdated = isOutdated
            )
        }

        WeatherConditionStatus.FAVORABLE -> setTintedDefaultIcon(
            context = context,
            color = Color.rgb(30, 142, 62),
            isFocused = isFocused,
            isOutdated = isOutdated
        )

        null -> setTintedDefaultIcon(
            context = context,
            color = Color.GRAY,
            isFocused = isFocused,
            isOutdated = isOutdated
        )
    }
}

fun Marker.setUserLocationArrowIcon(context: Context) {
    icon = MapMarkerIconCache
        .userLocationArrow()
        .toDrawable(context.resources)
}

private fun createMapPinIcon(
    color: Int,
    isFocused: Boolean,
    isOutdated: Boolean
): Bitmap {
    val width = 72
    val height = 88
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path().apply {
        moveTo(36f, 84f)
        cubicTo(22f, 62f, 14f, 49f, 14f, 31f)
        cubicTo(14f, 18f, 24f, 8f, 36f, 8f)
        cubicTo(48f, 8f, 58f, 18f, 58f, 31f)
        cubicTo(58f, 49f, 50f, 62f, 36f, 84f)
        close()
    }

    if (isFocused) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = Color.rgb(38, 117, 97)
        canvas.drawCircle(36f, 31f, 27f, paint)
    }

    paint.style = Paint.Style.FILL
    paint.color = color
    canvas.drawPath(path, paint)

    paint.color = Color.WHITE
    canvas.drawCircle(36f, 31f, 9f, paint)
    if (isOutdated) {
        drawOutdatedBadge(canvas, paint, centerX = 55f, centerY = 18f)
    }

    return bitmap
}

private fun createUserLocationArrowBitmap(): Bitmap {
    val size = 72
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.style = Paint.Style.FILL
    paint.color = Color.argb(210, 255, 255, 255)
    canvas.drawCircle(36f, 36f, 31f, paint)

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    paint.color = Color.rgb(25, 118, 210)
    canvas.drawCircle(36f, 36f, 27f, paint)

    paint.style = Paint.Style.FILL
    paint.color = Color.rgb(25, 118, 210)
    val arrow = Path().apply {
        moveTo(36f, 10f)
        lineTo(56f, 58f)
        lineTo(36f, 48f)
        lineTo(16f, 58f)
        close()
    }
    canvas.drawPath(arrow, paint)

    return bitmap
}

private fun createWeatherAlertIcon(
    context: Context,
    status: WeatherConditionStatus,
    isFocused: Boolean,
    isOutdated: Boolean
): BitmapDrawable {
    return MapMarkerIconCache
        .weatherAlert(
            status = status,
            isFocused = isFocused,
            isOutdated = isOutdated
        )
        .toDrawable(context.resources)
}

private fun createWeatherAlertBitmap(
    status: WeatherConditionStatus,
    isFocused: Boolean,
    isOutdated: Boolean
): Bitmap {
    val width = 76
    val height = 88
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val alertColor = when (status) {
        WeatherConditionStatus.ATTENTION -> Color.rgb(208, 145, 0)
        WeatherConditionStatus.DANGEROUS -> Color.rgb(198, 40, 40)
        WeatherConditionStatus.FAVORABLE -> Color.rgb(30, 142, 62)
    }

    if (isFocused) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = Color.rgb(38, 117, 97)
        canvas.drawCircle(38f, 57f, 17f, paint)
    }

    paint.style = Paint.Style.FILL
    paint.color = alertColor
    canvas.drawCircle(38f, 58f, 11f, paint)

    paint.color = Color.WHITE
    canvas.drawCircle(38f, 58f, 5f, paint)

    paint.color = alertColor
    val cloudBase = RectF(15f, 11f, 61f, 37f)
    canvas.drawRoundRect(cloudBase, 13f, 13f, paint)
    canvas.drawCircle(27f, 18f, 10f, paint)
    canvas.drawCircle(39f, 15f, 13f, paint)
    canvas.drawCircle(51f, 20f, 10f, paint)

    paint.color = Color.WHITE
    paint.strokeWidth = 4f
    paint.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(38f, 18f, 38f, 27f, paint)
    canvas.drawPoint(38f, 32f, paint)
    if (isOutdated) {
        drawOutdatedBadge(canvas, paint, centerX = 58f, centerY = 18f)
    }

    return bitmap
}

private fun drawOutdatedBadge(
    canvas: Canvas,
    paint: Paint,
    centerX: Float,
    centerY: Float
) {
    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    canvas.drawCircle(centerX, centerY, 12f, paint)

    paint.color = Color.rgb(208, 145, 0)
    canvas.drawCircle(centerX, centerY, 9f, paint)

    paint.color = Color.WHITE
    paint.strokeWidth = 3f
    paint.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(centerX, centerY - 5f, centerX, centerY + 2f, paint)
    canvas.drawPoint(centerX, centerY + 6f, paint)
}

private object MapMarkerIconCache {
    private val pinBitmaps = ConcurrentHashMap<PinIconKey, Bitmap>()
    private val alertBitmaps = ConcurrentHashMap<AlertIconKey, Bitmap>()
    @Volatile
    private var userLocationArrow: Bitmap? = null

    fun mapPin(color: Int, isFocused: Boolean, isOutdated: Boolean): Bitmap {
        return pinBitmaps.getOrPut(
            PinIconKey(
                color = color,
                isFocused = isFocused,
                isOutdated = isOutdated
            )
        ) {
            createMapPinIcon(color = color, isFocused = isFocused, isOutdated = isOutdated)
        }
    }

    fun weatherAlert(
        status: WeatherConditionStatus,
        isFocused: Boolean,
        isOutdated: Boolean
    ): Bitmap {
        return alertBitmaps.getOrPut(
            AlertIconKey(
                status = status,
                isFocused = isFocused,
                isOutdated = isOutdated
            )
        ) {
            createWeatherAlertBitmap(
                status = status,
                isFocused = isFocused,
                isOutdated = isOutdated
            )
        }
    }

    fun userLocationArrow(): Bitmap {
        return userLocationArrow ?: synchronized(this) {
            userLocationArrow ?: createUserLocationArrowBitmap().also { bitmap ->
                userLocationArrow = bitmap
            }
        }
    }
}

private data class PinIconKey(
    val color: Int,
    val isFocused: Boolean,
    val isOutdated: Boolean
)

private data class AlertIconKey(
    val status: WeatherConditionStatus,
    val isFocused: Boolean,
    val isOutdated: Boolean
)
