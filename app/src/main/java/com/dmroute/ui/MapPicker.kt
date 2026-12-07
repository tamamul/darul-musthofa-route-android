package com.dmroute.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@Composable
fun MapPickerDialog(
    initLat: Double?, initLng: Double?,
    onDismiss: () -> Unit, onPick: (Double, Double) -> Unit
) {
    val ctx = LocalContext.current
    var picked by remember {
        mutableStateOf(if (initLat != null && initLng != null) GeoPoint(initLat, initLng) else null)
    }
    var sat by remember { mutableStateOf(false) }
    val map = remember {
        MapView(ctx).apply {
            setMultiTouchControls(true); setTileSource(TileSourceFactory.MAPNIK)
            val start = picked
                ?: lastKnown(ctx)?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(-7.6682, 109.6525)   // awal peta (Kebumen); ganti bila perlu
            controller.setZoom(if (picked != null) 18.0 else 15.0)
            controller.setCenter(start)
            isTilesScaledToDpi = true
maxZoomLevel = 20.0
        }
    }
    DisposableEffect(Unit) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }

    fun goMe() {
        val l = lastKnown(ctx)
        if (l != null) {
            map.controller.setZoom(18.0)
            map.controller.animateTo(GeoPoint(l.latitude, l.longitude))
        } else Toast.makeText(ctx, "Lokasi belum tersedia. Nyalakan GPS.", Toast.LENGTH_SHORT).show()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { goMe() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    AndroidView({ map }, Modifier.fillMaxSize()) { m ->
                    	m.applyStyle(sat)
                        m.overlays.clear()
                        m.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                if (p != null) picked = GeoPoint(p.latitude, p.longitude)
                                return true
                            }
                            override fun longPressHelper(p: GeoPoint?): Boolean = false
                        }))
                        picked?.let { p ->
                            m.overlays.add(Marker(m).apply {
                                position = p
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            })
                        }
                        m.invalidate()
                    }
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        picked?.let { String.format(Locale.US, "%.6f, %.6f", it.latitude, it.longitude) }
                            ?: "Ketuk peta untuk menandai titik rumah",
                        fontWeight = FontWeight.SemiBold, color = Green)
                    OutlinedButton({
                        if (hasLocPerm(ctx)) goMe()
                        else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION))
                    }, Modifier.fillMaxWidth()) { Text("Ke Lokasi Saya") }
                    OutlinedButton(
                        { sat = !sat },
                        Modifier.fillMaxWidth()
                    ) {
                        Text(if (sat) "Tampilan Peta" else "Tampilan Satelit")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onDismiss, Modifier.weight(1f)) {
                            Text("Batal")
                        }
                        Button(
                            { picked?.let { onPick(it.latitude, it.longitude) } },
                            Modifier.weight(1f),
                            enabled = picked != null
                        ) {
                            Text("Pilih Titik Ini")
                        }
                    }
                }
            }
        }
    }
}