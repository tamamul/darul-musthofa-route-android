package com.dmroute.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dmroute.data.RouteInfo
import com.dmroute.data.RouteSvc
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import android.graphics.DashPathEffect
import java.util.Locale
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.ScaleBarOverlay

@Composable
fun App(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Triple("home", "Beranda", Icons.Filled.Home),
        Triple("list", "Tujuan", Icons.Filled.LocationOn),
        Triple("setting", "Setting", Icons.Filled.Settings)
    )
    Scaffold(bottomBar = {
        if (route in tabs.map { it.first }) NavigationBar(containerColor = Color.White) {
            tabs.forEach { (r, l, i) ->
                NavigationBarItem(
                    selected = route == r,
                    onClick = { nav.navigate(r) { popUpTo("home"); launchSingleTop = true } },
                    icon = { Icon(i, l) }, label = { Text(l) })
            }
        }
    }) { pad ->
        NavHost(nav, "home", Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm) { nav.navigate("list") } }
            composable("list") { ListScreen(vm) { nav.navigate("detail/$it") } }
            composable("detail/{id}") {
                DetailScreen(vm, it.arguments!!.getString("id")!!.toInt()) { nav.popBackStack() }
            }
            composable("setting") {
                SettingScreen(vm) { nav.navigate("home") { popUpTo("home"); launchSingleTop = true } }
            }
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, go: () -> Unit) {
    val total by vm.total.collectAsState()
    val done by vm.done.collectAsState()
    val desa by vm.villageCount.collectAsState()
    val q by vm.query.collectAsState()
    val msg by vm.syncMsg.collectAsState()

    val remaining = (total - done).coerceAtLeast(0)
    val progress = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.dmroute.R.drawable.logo),
                contentDescription = "Logo Darul Musthofa",
                modifier = Modifier.size(62.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
            Column {
                Text("DARUL MUSTHOFA", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Green)
                Text("ROUTE · SISTEM KUNJUNGAN", fontSize = 12.sp, color = Gold, fontWeight = FontWeight.SemiBold)
                Text("$desa desa terdaftar", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Progres Kunjungan", fontWeight = FontWeight.SemiBold, color = Green)
                    Spacer(Modifier.weight(1f))
                    Text("${(progress * 100).toInt()}%", fontWeight = FontWeight.Bold, color = Green)
                }
                Box(
                    Modifier.fillMaxWidth().height(10.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress).height(10.dp)
                            .background(Green, RoundedCornerShape(20.dp))
                    )
                }
                Text("$done dari $total tujuan telah dikunjungi", fontSize = 13.sp, color = Green)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardStat("Total", total, Modifier.weight(1f))
            DashboardStat("Selesai", done, Modifier.weight(1f))
            DashboardStat("Belum", remaining, Modifier.weight(1f))
        }

        OutlinedTextField(
            q,
            { vm.query.value = it },
            Modifier.fillMaxWidth(),
            placeholder = { Text("Cari nama atau alamat") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { go() })
        )

        Button(
            go,
            Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Gold,
                contentColor = Color(0xFF1A1A1A)
            )
        ) {
            Text("MULAI MENGANTAR", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.sync() }) {
                Text("Sinkronkan")
            }
            Spacer(Modifier.weight(1f))
            if (msg.isNotEmpty()) {
                Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DashboardStat(label: String, n: Int, modifier: Modifier) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$n", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Stat(label: String, n: Int, m: Modifier) {
    Card(m, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("$n", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(label, fontSize = 14.sp, color = Green)
        }
    }
}

@Composable
fun ListScreen(vm: MainViewModel, open: (Int) -> Unit) {
    val villages by vm.villages.collectAsState()
    val items by vm.recipients.collectAsState()
    val vid by vm.villageId.collectAsState()
    val q by vm.query.collectAsState()
    val done = items.count { it.done }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            q, { vm.query.value = it }, Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 8.dp),
            placeholder = { Text("Cari nama atau alamat") },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(vid == 0, { vm.villageId.value = 0 }, { Text("Semua") }) }
            items(villages, key = { it.id }) { v ->
                FilterChip(vid == v.id, { vm.villageId.value = v.id }, { Text(v.name) })
            }
        }
        Text("$done selesai · ${items.size - done} belum", Modifier.padding(16.dp, 12.dp),
            color = Green, fontWeight = FontWeight.SemiBold)
        if (items.isEmpty()) Text("Belum ada data. Tekan Sinkronkan di Beranda.", Modifier.padding(16.dp))
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.id }) { r ->
                Card(
                    Modifier.fillMaxWidth().clickable { open(r.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (r.done) MaterialTheme.colorScheme.primaryContainer else Color.White),
                    border = BorderStroke(1.dp, Color(0xFFD5DED9))
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(r.address, fontSize = 14.sp, maxLines = 2)
                        }
                        if (r.done) Icon(Icons.Filled.CheckCircle, "Selesai", tint = Green)
                    }
                }
            }
        }
    }
}


@SuppressLint("MissingPermission")
fun getLocation(ctx: Context, cb: (Location?) -> Unit) {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    val fine = ContextCompat.checkSelfPermission(
        ctx, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val providers = if (fine) {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    } else {
        listOf(LocationManager.NETWORK_PROVIDER)
    }

    val provider = providers.firstOrNull {
        runCatching { lm.isProviderEnabled(it) }.getOrDefault(false)
    }

    if (provider == null) {
        cb(null)
        return
    }

    try {
        lm.requestSingleUpdate(
            provider,
            object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) {
                    cb(location)
                }
            },
            android.os.Looper.getMainLooper()
        )
    } catch (e: SecurityException) {
        cb(null)
    }
}

fun routeText(route: RouteInfo): String {
    val distance = if (route.distance >= 1000) {
        String.format("%.1f km", route.distance / 1000)
    } else {
        "${route.distance.toInt()} meter"
    }

    val minutes = (route.duration / 60).toInt()
    val duration = if (minutes >= 60) {
        "${minutes / 60} jam ${minutes % 60} menit"
    } else {
        "$minutes menit"
    }

    return "Jarak $distance • Waktu $duration"
}

fun openNav(ctx: Context, lat: Double, lng: Double) {
    val navigation = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("google.navigation:q=$lat,$lng")
    ).setPackage("com.google.android.apps.maps")

    try {
        ctx.startActivity(navigation)
    } catch (e: ActivityNotFoundException) {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))
        )
    }
}

data class MapCmd(val id: Int, val dest: Boolean)

@Composable
fun MapBtn(t: String, onClick: () -> Unit) {
    Button(
        onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Green),
        elevation = ButtonDefaults.buttonElevation(4.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    ) { Text(t, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

fun dotIcon(ctx: Context): Drawable {
    val d = ctx.resources.displayMetrics.density
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xFF1A73E8.toInt())
        setStroke((3 * d).toInt(), android.graphics.Color.WHITE)
        setSize((24 * d).toInt(), (24 * d).toInt())
    }
}

@Composable
fun DetailScreen(vm: MainViewModel, id: Int, back: () -> Unit) {
    val r by remember(id) { vm.recipient(id) }.collectAsState(null)
    val villages by vm.villages.collectAsState()
    val ctx = LocalContext.current
    val me by rememberLiveLocation(ctx)
    var route by remember { mutableStateOf<RouteInfo?>(null) }
    var failed by remember { mutableStateOf(false) }
    var sat by remember { mutableStateOf(false) }
    var compassEnabled by remember { mutableStateOf(false) }
    val heading by rememberCompassHeading(compassEnabled)
    var cmd by remember { mutableStateOf(MapCmd(0, false)) }
    val lat = r?.latitude
    val lng = r?.longitude
    val key = me?.let { String.format(Locale.US, "%.3f,%.3f", it.latitude, it.longitude) }
    LaunchedEffect(key, lat, lng) {
        val m = me
        if (m != null && lat != null && lng != null) {
            val res = RouteSvc.fetch(m.latitude, m.longitude, lat, lng)
            if (res != null) { route = res; failed = false } else failed = true
        }
    }
    val x = r ?: return
    val rt = route
    val status = when {
        rt != null -> routeText(rt)
        me == null -> "Mencari lokasi Anda…"
        failed -> "Rute jalan belum tersedia. Garis putus-putus = arah lurus ke tujuan."
        else -> "Menghitung rute…"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelMaxHeight = maxHeight * 0.48f

        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                MapBox(
                    x.latitude, x.longitude, me, rt, failed, sat, cmd,
                    compassEnabled, heading, Modifier.fillMaxSize()
                )
                FilledIconButton(back, Modifier.padding(12.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                }
                Column(
                    Modifier.align(Alignment.TopEnd).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    MapBtn(if (sat) "Peta" else "Satelit") { sat = !sat }
                    MapBtn("Lihat Rute") { cmd = MapCmd(cmd.id + 1, false) }
                    MapBtn("Zoom Tujuan") { cmd = MapCmd(cmd.id + 1, true) }
                    MapBtn(if (compassEnabled) "Utara" else "Ikuti HP") {
                        compassEnabled = !compassEnabled
                    }
                    if (compassEnabled && heading == null) {
                        MapBtn("Sensor tidak tersedia") {
                            compassEnabled = false
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = panelMaxHeight)
                    .align(Alignment.BottomCenter),
                color = Color.White.copy(alpha = 0.84f),
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        x.name,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Green,
                        maxLines = 2
                    )

                    Text(
                        villages.firstOrNull { it.id == x.villageId }?.name ?: "",
                        fontSize = 14.sp,
                        color = Gold,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        x.address,
                        fontSize = 14.sp,
                        color = Color(0xFF333333)
                    )

                    x.note?.takeIf { it.isNotBlank() }?.let {
                        Surface(
                            color = Color(0xFFFFF8E1),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFE6C85A))
                        ) {
                            Text(
                                "Patokan: $it",
                                Modifier.fillMaxWidth().padding(7.dp),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        status,
                        fontSize = 14.sp,
                        fontWeight = if (rt != null) FontWeight.Bold else FontWeight.Normal,
                        color = if (rt != null) Green else Color.Gray
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            { openNav(ctx, x.latitude, x.longitude) },
                            Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold,
                                contentColor = Color(0xFF1A1A1A)
                            ),
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            Text("NAVIGASI", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            { vm.setVisited(x.id, !x.done) },
                            Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            Text(
                                if (x.done) "Batalkan Tanda" else "Tandai Sudah Dikunjungi",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCompassHeading(enabled: Boolean): State<Float?> {
    val ctx = LocalContext.current
    val manager = remember {
        ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val heading = remember { mutableStateOf<Float?>(null) }

    DisposableEffect(enabled) {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val matrix = FloatArray(9)
                val orientation = FloatArray(3)

                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, orientation)

                val azimuth = (
                    Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f
                ) % 360f

                val previous = heading.value
                if (previous == null) {
                    heading.value = azimuth
                } else {
                    val delta = (azimuth - previous + 540f) % 360f - 180f
                    heading.value = (previous + delta * 0.20f + 360f) % 360f
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        heading.value = null

        if (enabled && sensor != null) {
            manager.registerListener(
                listener, sensor, SensorManager.SENSOR_DELAY_UI
            )
        }

        onDispose {
            manager.unregisterListener(listener)
        }
    }

    return heading
}

@Composable
fun MapBox(
    lat: Double, lng: Double, me: Location?, route: RouteInfo?,
    straight: Boolean, sat: Boolean, cmd: MapCmd,
    compassEnabled: Boolean, heading: Float?, modifier: Modifier
) {
    val ctx = LocalContext.current
    val map = remember {
        MapView(ctx).apply {
            setMultiTouchControls(true)
            isTilesScaledToDpi = true   // huruf dan ikon peta ikut membesar di layar HP
            maxZoomLevel = 20.0
        }
    }
    val fitted = remember { arrayOf("") }
    val lastCmd = remember { intArrayOf(0) }
    DisposableEffect(Unit) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    AndroidView({ map }, modifier) { m ->
        m.setMapOrientation(
            if (compassEnabled && heading != null) -heading else 0f
        )
        m.applyStyle(sat)
        val dest = GeoPoint(lat, lng)
        val mine = me?.let { GeoPoint(it.latitude, it.longitude) }
        m.overlays.clear()
        if (route != null) {
            m.overlays.add(Polyline().apply {
                setPoints(route.points.map { GeoPoint(it.first, it.second) })
                outlinePaint.color = if (sat) 0xFFFFD54F.toInt() else 0xFF1B4D3E.toInt()
                outlinePaint.strokeWidth = 14f
            })
        } else if (mine != null && straight) {
            m.overlays.add(Polyline().apply {
                setPoints(listOf(mine, dest))
                outlinePaint.color = if (sat) 0xFFFFD54F.toInt() else 0xFF1B4D3E.toInt()
                outlinePaint.strokeWidth = 10f
                outlinePaint.pathEffect = DashPathEffect(floatArrayOf(28f, 18f), 0f)
            })
        }
        m.overlays.add(Marker(m).apply {
            position = dest; title = "Tujuan"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        })
        mine?.let { p ->
            m.overlays.add(Marker(m).apply {
                position = p; title = "Posisi Anda"
                icon = dotIcon(ctx)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }
        m.overlays.add(ScaleBarOverlay(m).apply { setAlignBottom(true) })
        m.overlays.add(CopyrightOverlay(ctx))

        val fk = "${route != null}-${mine != null}"
        if (cmd.id != lastCmd[0]) {
            lastCmd[0] = cmd.id
            if (cmd.dest) {
                m.controller.setZoom(19.0); m.controller.setCenter(dest); fitted[0] = fk
            } else fitted[0] = ""
        }
        if (fitted[0] != fk) {
            fitted[0] = fk
            val pts = route?.points?.map { GeoPoint(it.first, it.second) } ?: listOfNotNull(mine, dest)
            if (pts.size > 1) {
                val box = BoundingBox.fromGeoPoints(pts)
                m.post { m.zoomToBoundingBox(box, false, 120) }
            } else { m.controller.setZoom(18.0); m.controller.setCenter(dest) }
        }
        m.invalidate()
    }
}