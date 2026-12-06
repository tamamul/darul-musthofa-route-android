package com.dmroute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable data class Geo(val coordinates: List<List<Double>>)
@Serializable data class Rt(val distance: Double, val duration: Double, val geometry: Geo)
@Serializable data class OsrmResp(val routes: List<Rt> = emptyList())
data class RouteInfo(val distance: Double, val duration: Double, val points: List<Pair<Double, Double>>)

object RouteSvc {
    // Server demo publik: cukup untuk uji. Kalau petugas banyak, pasang OSRM sendiri lalu ganti BASE.
    const val BASE = "https://router.project-osrm.org"
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(fLat: Double, fLng: Double, tLat: Double, tLng: Double): RouteInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$BASE/route/v1/driving/$fLng,$fLat;$tLng,$tLat?overview=full&geometries=geojson"
                val body = http.newCall(Request.Builder().url(url).header("User-Agent", "DMRoute").build())
                    .execute().use { it.body!!.string() }
                json.decodeFromString<OsrmResp>(body).routes.firstOrNull()?.let {
                    RouteInfo(it.distance, it.duration, it.geometry.coordinates.map { c -> c[1] to c[0] })
                }
            }.getOrNull()
        }
}