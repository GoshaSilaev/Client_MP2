package com.example.myapplication.ui.components

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory

internal val RoutePlannerTileSource = TileSourceFactory.MAPNIK
internal val RoutePlannerOfflineTileSource = TileSourceFactory.OpenTopo

internal fun routePlannerOfflineTileSourceAcceptsBulkDownload(): Boolean {
    val onlineTileSource = RoutePlannerOfflineTileSource as? OnlineTileSourceBase ?: return false
    return onlineTileSource.tileSourcePolicy.acceptsBulkDownload()
}
