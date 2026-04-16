package com.example.myapplication.ui.components

import org.osmdroid.views.overlay.Marker

fun Marker.setTintedDefaultIcon(color: Int) {
    icon = icon?.mutate()?.apply {
        setTint(color)
    }
}
