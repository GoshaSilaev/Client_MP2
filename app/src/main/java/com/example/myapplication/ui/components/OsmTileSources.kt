package com.example.myapplication.ui.components

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory

internal val RoutePlannerTileSource = TileSourceFactory.OpenTopo

internal fun routePlannerTileSourceAcceptsBulkDownload(): Boolean {
    val onlineTileSource = RoutePlannerTileSource as? OnlineTileSourceBase ?: return false
    return onlineTileSource.tileSourcePolicy.acceptsBulkDownload()
}
