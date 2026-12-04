package com.example.drivesafe.ui.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.components.*
import com.example.drivesafe.ui.theme.*
import com.example.drivesafe.viewmodel.DeviceUiState

@Composable
fun ContactsScreen(
    ui: DeviceUiState,
    config: DeviceConfig,
    needsSync: Boolean,
    onAdd: (String, String, (String?) -> Unit) -> Unit,
    onUpdate: (String, String, String, (String?) -> Unit) -> Unit,
    onDelete: (String) -> Unit,
    onPrimary: (String) -> Unit,
    onSync: () -> Unit,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    editing: Boolean,
    onEditing: (Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<EmergencyContact?>(null) }
    var deleting by remember { mutableStateOf<EmergencyContact?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    val contacts = config.contacts.sortedBy { it.priority }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "DAFTAR AKTIF",
                        color = BrandBlue,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text("Kontak Darurat", style = MaterialTheme.typography.headlineSmall)
                }
                if (editing)
                    IconButton(onClick = { onEditing(false) }) {
                        FigmaAsset("f25_2103_container", description = "Selesai mengedit kontak")
                    }
                else
                    Surface(color = Color(0xFFD7E3FF), shape = CircleShape) {
                        Text(
                            "${contacts.size}/5",
                            color = BrandDeep,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
            }
        }
        if (contacts.isEmpty())
            item {
                SectionCard("Belum ada kontak") {
                    Text(
                        "Tambahkan keluarga atau orang terdekat. Kontak prioritas pertama juga menerima panggilan dari alat.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        items(contacts, key = { it.id }) { contact ->
            OutlinedCard(
                onClick = { if (editing) selected = contact },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier.size(48.dp).background(Color(0xFFFFDAD6), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        FigmaAsset(if (editing) "f25_2103_container1" else "f9_1827_container")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            contact.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            contact.phone,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Muted,
                        )
                    }
                    if (editing)
                        IconButton(onClick = { deleting = contact }) {
                            FigmaAsset("f25_2103_container2", description = "Hapus ${contact.name}")
                        }
                }
            }
        }
        if (editing) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nama Kontak", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    DriveSafeTextField(
                        name,
                        {
                            name = it
                            error = null
                        },
                        "Contoh: Ayah",
                    )
                    Text("Nomor", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    DriveSafeTextField(
                        phone,
                        {
                            phone = it
                            error = null
                        },
                        "Contoh: +628123457892",
                        KeyboardType.Phone,
                    )
                    error?.let {
                        Text(it, color = Danger, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            onAdd(name, phone) {
                                error = it
                                if (it == null) {
                                    name = ""
                                    phone = ""
                                }
                            }
                        },
                        enabled = contacts.size < 5,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = CircleShape,
                    ) {
                        FigmaAsset("f25_2103_container3")
                        Spacer(Modifier.width(12.dp))
                        Text("TAMBAH KONTAK BARU")
                    }
                }
            }
        } else {
            item {
                Button(
                    onClick = { onEditing(true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = CircleShape,
                ) {
                    FigmaAsset("f9_1827_container1")
                    Spacer(Modifier.width(12.dp))
                    Text("TAMBAH/EDIT KONTAK")
                }
            }
            item {
                Surface(color = Color(0xFFD8E2FF), shape = RoundedCornerShape(12.dp)) {
                    Row(
                        Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        FigmaAsset("f9_1827_margin")
                        Column {
                            Text(
                                "Keamanan Utama Anda",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF08234B),
                            )
                            Text(
                                "Kontak di bawah ini akan menerima lokasi GPS secara otomatis melalui pesan teks (SMS) setelah kecelakaan terdeteksi oleh alat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF08234B),
                            )
                        }
                    }
                }
            }
        }
        if (editing || needsSync)
            item {
                SectionCard("Sinkronisasi kontak") {
                    Text(
                        if (needsSync) "Perubahan tersimpan di HP dan belum dikonfirmasi alat."
                        else "Isi aplikasi sudah dikonfirmasi alat.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = onSync,
                        enabled = ui.isOnline && !ui.isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (ui.isSyncing) "Memeriksa isi alat…" else "SIMPAN KE ALAT")
                    }
                    if (!ui.isOnline)
                        Text(
                            "Hubungkan alat melalui tab IoT.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    TextButton(onClick = onRefresh, enabled = ui.isOnline && !ui.isReadingConfig) {
                        Text(if (ui.isReadingConfig) "Membaca…" else "Baca kontak dari alat")
                    }
                    ui.deviceConfig?.let { snapshot ->
                        Text(
                            "Pada alat: ${snapshot.contactCount}/${snapshot.maxContacts} kontak",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        snapshot.contacts
                            .sortedBy { it.priority }
                            .forEach {
                                Text(
                                    "${it.priority}. ${it.name} · ${it.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        if (!snapshot.matches(config))
                            TextButton(onClick = { confirmImport = true }) {
                                Text("Gunakan data dari alat")
                            }
                    }
                }
            }
    }
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${c.name}?") },
            text = { Text("Perubahan berlaku pada alat setelah disimpan ke alat.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(c.id)
                        deleting = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Batal") } },
        )
    }
    selected?.let { contact ->
        var editName by remember(contact.id) { mutableStateOf(contact.name) }
        var editPhone by remember(contact.id) { mutableStateOf(contact.phone) }
        var editError by remember(contact.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Ubah kontak") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        editName,
                        { editName = it },
                        label = { Text("Nama") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        editPhone,
                        { editPhone = it },
                        label = { Text("Nomor") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    if (contact.priority != 1)
                        TextButton(
                            onClick = {
                                onPrimary(contact.id)
                                selected = null
                            }
                        ) {
                            Text("Jadikan kontak utama")
                        }
                    editError?.let { Text(it, color = Danger) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdate(contact.id, editName, editPhone) {
                            if (it == null) selected = null else editError = it
                        }
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Batal") } },
        )
    }
    if (confirmImport)
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Gunakan data alat?") },
            text = { Text("Kontak dan pengaturan lokal akan diganti dengan isi alat.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmImport = false
                        onImport()
                    }
                ) {
                    Text("Gunakan")
                }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Batal") } },
        )
}
