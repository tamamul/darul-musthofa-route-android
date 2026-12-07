package com.dmroute.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dmroute.data.RecipientIn
import com.dmroute.data.RecipientRow
import com.dmroute.data.VillageEntity

@Composable
fun PinDialog(vm: MainViewModel, close: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    val err by vm.adminMsg.collectAsState()
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Masukkan PIN") },
        text = {
            Column {
                OutlinedTextField(
                    pin, { pin = it.filter(Char::isDigit).take(8) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { Button({ vm.unlock(pin) }, enabled = pin.length >= 4) { Text("Buka") } },
        dismissButton = { TextButton(close) { Text("Batal") } })
}

@Composable
fun BigBtn(t: String, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp)) {
        Text(t, fontSize = 18.sp)
    }
}

@Composable
fun SettingScreen(vm: MainViewModel, close: () -> Unit) {
    val unlocked by vm.unlocked.collectAsState()
    val msg by vm.adminMsg.collectAsState()
    var page by remember { mutableStateOf("menu") }
    DisposableEffect(Unit) { onDispose { vm.lock() } }
    if (!unlocked) { PinDialog(vm, close); return }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (page != "menu") IconButton({ page = "menu" }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
            }
            Text("Setting", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Green)
        }
        if (msg.isNotEmpty()) Text(msg, fontWeight = FontWeight.SemiBold, color = Green)
        when (page) {
            "menu" -> {
                BigBtn("Data Tujuan") { page = "recipients" }
                BigBtn("Desa") { page = "villages" }
                BigBtn("Pengaturan Aplikasi") { page = "app" }
                OutlinedButton({ close() }, Modifier.fillMaxWidth().height(52.dp)) { Text("Kunci & Keluar") }
            }
            "recipients" -> RecipientsPage(vm)
            "villages" -> VillagesPage(vm)
            else -> AppPage(vm)
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, dismiss: () -> Unit, ok: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { Button(ok) { Text("Hapus") } },
        dismissButton = { TextButton(dismiss) { Text("Batal") } })
}

@Composable
fun NameDialog(title: String, init: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var n by remember { mutableStateOf(init) }
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(title) },
        text = { OutlinedTextField(n, { n = it }, singleLine = true, label = { Text("Nama desa") }) },
        confirmButton = { Button({ save(n.trim()) }, enabled = n.isNotBlank()) { Text("Simpan") } },
        dismissButton = { TextButton(dismiss) { Text("Batal") } })
}

@Composable
fun ColumnScope.VillagesPage(vm: MainViewModel) {
    val list by vm.villages.collectAsState()
    var add by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<VillageEntity?>(null) }
    var del by remember { mutableStateOf<VillageEntity?>(null) }
    Button({ add = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("+ Tambah Desa") }
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.id }) { v ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(v.name, Modifier.weight(1f), fontSize = 18.sp)
                    IconButton({ edit = v }) { Icon(Icons.Filled.Edit, "Edit") }
                    IconButton({ del = v }) { Icon(Icons.Filled.Delete, "Hapus") }
                }
            }
        }
    }
    if (add) NameDialog("Tambah Desa", "", { add = false }) { vm.addVillage(it); add = false }
    edit?.let { e -> NameDialog("Edit Desa", e.name, { edit = null }) { vm.editVillage(e.id, it); edit = null } }
    del?.let { d -> ConfirmDialog("Hapus desa?", d.name, { del = null }) { vm.delVillage(d.id); del = null } }
}

fun parseCoord(s: String): Pair<Double, Double>? {
    val n = Regex("-?\\d+(?:[.,]\\d+)?").findAll(s)
        .map { it.value.replace(',', '.').toDouble() }.toList()
    if (n.size != 2) return null
    val (a, b) = n
    return if (a in -90.0..90.0 && b in -180.0..180.0) a to b else null
}

@Composable
fun RecipientForm(
    init: RecipientRow?, villages: List<VillageEntity>,
    dismiss: () -> Unit, save: (RecipientIn) -> Unit
) {
    var name by remember { mutableStateOf(init?.name ?: "") }
    var addr by remember { mutableStateOf(init?.address ?: "") }
    var coord by remember { mutableStateOf(init?.let { "${it.latitude}, ${it.longitude}" } ?: "") }
    var note by remember { mutableStateOf(init?.note ?: "") }
    var vid by remember { mutableStateOf(init?.villageId ?: villages.firstOrNull()?.id ?: 0) }
    var menu by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val c = parseCoord(coord)
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (init == null) "Tambah Tujuan" else "Edit Tujuan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) {
                        Text(villages.firstOrNull { it.id == vid }?.name ?: "Pilih desa")
                    }
                    DropdownMenu(menu, { menu = false }) {
                        villages.forEach { v ->
                            DropdownMenuItem(text = { Text(v.name) }, onClick = { vid = v.id; menu = false })
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nama penerima") })
                OutlinedTextField(addr, { addr = it }, label = { Text("Alamat lengkap") })
                OutlinedTextField(
                    coord, { coord = it }, label = { Text("Koordinat: latitude, longitude") },
                    supportingText = { Text("Tekan lama di Google Maps, salin angka koordinat, tempel di sini") },
                    isError = coord.isNotBlank() && c == null)
                OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") })
                OutlinedButton({ showPicker = true }, Modifier.fillMaxWidth()) {
    Text(if (c == null) "Pilih Lokasi di Peta" else "Ubah Lokasi di Peta")
}
            }
        },
        confirmButton = {
            Button(
                {
                    c?.let {
                        save(RecipientIn(vid, name.trim(), addr.trim(), it.first, it.second,
                            note.trim().ifEmpty { null }))
                    }
                },
                enabled = vid != 0 && name.isNotBlank() && addr.isNotBlank() && c != null
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(dismiss) { Text("Batal") } })
        if (showPicker) MapPickerDialog(c?.first, c?.second, { showPicker = false }) { a, b ->
    coord = String.format(java.util.Locale.US, "%.6f, %.6f", a, b)
    showPicker = false
}
}

@Composable
fun ColumnScope.RecipientsPage(vm: MainViewModel) {
    var q by remember { mutableStateOf("") }
    val list by remember(q) { vm.repo.recipients(0, q.trim()) }.collectAsState(emptyList())
    val villages by vm.villages.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<RecipientRow?>(null) }
    var del by remember { mutableStateOf<RecipientRow?>(null) }
    Button({ adding = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("+ Tambah Tujuan") }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Cari") })
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(12.dp)) {
                        Text(r.name, fontWeight = FontWeight.Bold)
                        Text(r.address, maxLines = 1, fontSize = 13.sp)
                    }
                    IconButton({ edit = r }) { Icon(Icons.Filled.Edit, "Edit") }
                    IconButton({ del = r }) { Icon(Icons.Filled.Delete, "Hapus") }
                }
            }
        }
    }
    if (adding) RecipientForm(null, villages, { adding = false }) { vm.addRecipient(it); adding = false }
    edit?.let { e -> RecipientForm(e, villages, { edit = null }) { vm.editRecipient(e.id, it); edit = null } }
    del?.let { d -> ConfirmDialog("Hapus tujuan?", d.name, { del = null }) { vm.delRecipient(d.id); del = null } }
}

@Composable
fun ColumnScope.AppPage(vm: MainViewModel) {
    val ctx = LocalContext.current
    val s by vm.syncMsg.collectAsState()
    var pin by remember { mutableStateOf("") }
    val ver = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "-"
    }
    val exp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        u?.let { vm.backup(it) }
    }
    val imp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { vm.restore(it) }
    }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            pin, { pin = it.filter(Char::isDigit).take(8) }, Modifier.fillMaxWidth(),
            label = { Text("PIN baru (4-8 angka)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Button({ vm.changePin(pin); pin = "" }, Modifier.fillMaxWidth().height(52.dp), enabled = pin.length >= 4) {
            Text("Ubah PIN")
        }
        Button({ vm.sync() }, Modifier.fillMaxWidth().height(52.dp)) { Text("Sinkronkan Sekarang") }
        if (s.isNotEmpty()) Text(s)
        Button({ exp.launch("dmroute-backup.json") }, Modifier.fillMaxWidth().height(52.dp)) { Text("Backup Data") }
        OutlinedButton({ imp.launch(arrayOf("application/json", "*/*")) }, Modifier.fillMaxWidth().height(52.dp)) {
            Text("Pulihkan Data")
        }
        Text("Versi $ver", color = Color.Gray)
    }
}