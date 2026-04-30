package com.example.myapplication.ui.components

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import org.osmdroid.views.MapView

@SuppressLint("ClickableViewAccessibility")
internal fun MapView.installMapGestureParentInterceptor() {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_POINTER_UP -> view.requestParentTouchInterception(disallow = true)

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> view.requestParentTouchInterception(disallow = false)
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
