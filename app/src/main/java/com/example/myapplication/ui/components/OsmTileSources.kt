package com.example.myapplication.ui.components

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource

internal val RoutePlannerTileSource = TileSourceFactory.MAPNIK
internal val RoutePlannerOfflineTileSource = XYTileSource(
    RoutePlannerTileSource.name(),
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors",
    TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_PREVENTIVE or
            TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or
            TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED
    )
)

internal fun routePlannerOfflineTileSourceAcceptsBulkDownload(): Boolean {
    val onlineTileSource = RoutePlannerOfflineTileSource as? OnlineTileSourceBase ?: return false
    return onlineTileSource.tileSourcePolicy.acceptsBulkDownload()
}

internal fun routePlannerOfflineTilesShareVisibleMapCache(): Boolean {
    return RoutePlannerOfflineTileSource.name() == RoutePlannerTileSource.name()
}
