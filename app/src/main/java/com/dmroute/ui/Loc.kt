package com.dmroute.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat

private val FINE = Manifest.permission.ACCESS_FINE_LOCATION
private val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION

fun hasLocPerm(ctx: Context) = listOf(FINE, COARSE)
    .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
fun lastKnown(ctx: Context): Location? {
    if (!hasLocPerm(ctx)) return null
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return lm.getProviders(true)
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
}

@SuppressLint("MissingPermission")
@Composable
fun rememberLiveLocation(ctx: Context): State<Location?> {
    val loc = remember { mutableStateOf(lastKnown(ctx)) }
    var granted by remember { mutableStateOf(hasLocPerm(ctx)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasLocPerm(ctx)
    }
    LaunchedEffect(Unit) { if (!granted) ask.launch(arrayOf(FINE, COARSE)) }
    DisposableEffect(granted) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = object : LocationListener {
            override fun onLocationChanged(location: Location) { loc.value = location }
        }
        if (granted) {
            lastKnown(ctx)?.let { loc.value = it }
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
                .forEach { runCatching { lm.requestLocationUpdates(it, 4000L, 5f, l, Looper.getMainLooper()) } }
        }
        onDispose { runCatching { lm.removeUpdates(l) } }
    }
    return loc
}