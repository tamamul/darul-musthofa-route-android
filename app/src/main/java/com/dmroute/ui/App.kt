package com.dmroute.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun App(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Triple("home", "Beranda", Icons.Filled.Home),
        Triple("list", "Tujuan", Icons.AutoMirrored.Filled.List),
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
            composable("setting") { SettingScreen(vm) }
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, go: () -> Unit) {
    val total by vm.total.collectAsState()
    val desa by vm.villageCount.collectAsState()
    val q by vm.query.collectAsState()
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).background(Green, CircleShape), contentAlignment = Alignment.Center) {
                Text("DM", color = Gold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Column {
                Text("Darul Musthofa", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Green)
                Text("Route", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gold)
            }
        }
        OutlinedTextField(
            q, { vm.query.value = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("Cari nama atau alamat") },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { go() }))
        Button(
            go, Modifier.fillMaxWidth().height(72.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF1A1A1A))
        ) { Text("MULAI MENGANTAR", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Total Tujuan", total, Modifier.weight(1f))
            Stat("Desa", desa, Modifier.weight(1f))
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
        if (items.isEmpty()) Text("Belum ada data. Isi token lalu sinkronkan di Setting.", Modifier.padding(16.dp))
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

@Composable
fun DetailScreen(vm: MainViewModel, id: Int, back: () -> Unit) {
    val r by remember(id) { vm.recipient(id) }.collectAsState(null)
    val villages by vm.villages.collectAsState()
    val ctx = LocalContext.current
    val x = r ?: return
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            MapBox(x.latitude, x.longitude, Modifier.fillMaxSize())
            FilledIconButton(back, Modifier.padding(12.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(x.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(villages.firstOrNull { it.id == x.villageId }?.name ?: "",
                color = Gold, fontWeight = FontWeight.SemiBold)
            Text(x.address, fontSize = 16.sp)
            x.note?.takeIf { it.isNotBlank() }?.let { Text("Catatan: $it", fontSize = 14.sp) }
            Button(
                { openNav(ctx, x.latitude, x.longitude) },
                Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF1A1A1A))
            ) { Text("NAVIGASI", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton({ vm.setVisited(x.id, !x.done) }, Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (x.done) "Batalkan Tanda" else "Tandai Sudah Dikunjungi")
            }
        }
    }
}

fun openNav(ctx: Context, lat: Double, lng: Double) {
    val g = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lng"))
        .setPackage("com.google.android.apps.maps")
    try { ctx.startActivity(g) } catch (e: ActivityNotFoundException) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))) }
    }
}

@Composable
fun MapBox(lat: Double, lng: Double, modifier: Modifier) {
    val ctx = LocalContext.current
    val map = remember {
        MapView(ctx).apply { setMultiTouchControls(true); setTileSource(TileSourceFactory.MAPNIK) }
    }
    DisposableEffect(Unit) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    AndroidView({ map }, modifier) { m ->
        val p = GeoPoint(lat, lng)
        m.controller.setZoom(17.0); m.controller.setCenter(p)
        m.overlays.clear()
        m.overlays.add(Marker(m).apply { position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
        m.invalidate()
    }
}

@Composable
fun SettingScreen(vm: MainViewModel) {
    var token by remember { mutableStateOf(vm.repo.prefs.token) }
    val msg by vm.syncMsg.collectAsState()
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Setting", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Green)
        OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text("Token perangkat") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Button({ vm.saveToken(token); vm.sync() }, Modifier.fillMaxWidth().height(56.dp)) {
            Text("Simpan & Sinkronkan")
        }
        if (msg.isNotEmpty()) Text(msg)
        Text("Proteksi PIN dan kelola data ditambahkan di Tahap 4.", color = Color.Gray)
    }
}