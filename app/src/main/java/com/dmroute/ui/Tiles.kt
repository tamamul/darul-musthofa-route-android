package com.dmroute.ui

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView

object Tiles {
    // Citra satelit Esri (urutan URL: zoom/y/x)
    val satellite = object : OnlineTileSourceBase(
        "EsriSatellite", 0, 19, 256, "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
        "Imagery © Esri, Maxar, Earthstar Geographics"
    ) {
        override fun getTileURLString(t: Long): String =
            baseUrl + MapTileIndex.getZoom(t) + "/" + MapTileIndex.getY(t) + "/" + MapTileIndex.getX(t)
    }
}

fun MapView.applyStyle(sat: Boolean) {
    val src = if (sat) Tiles.satellite else TileSourceFactory.MAPNIK
    if (tileProvider.tileSource.name() != src.name()) setTileSource(src)
}