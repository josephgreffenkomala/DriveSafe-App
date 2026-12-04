package com.example.drivesafe.ui.device

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.drivesafe.ble.BleJsonParser
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.components.*
import com.example.drivesafe.ui.home.profileLabel
import com.example.drivesafe.ui.theme.*
import com.example.drivesafe.viewmodel.DeviceUiState

@Composable
fun DeviceScreen(
    ui: DeviceUiState,
    config: DeviceConfig,
    onScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (BleDevice) -> Unit,
    onDisconnect: () -> Unit,
    onForget: () -> Unit,
    onSaveSettings: (String, String, Int, (String?) -> Unit) -> Unit,
    onRecalibrate: () -> Unit,
    onCheckBalance: (String) -> Unit,
    onTestSms: () -> Unit,
    onSimulateCrash: () -> Unit,
    onSensor: () -> Unit,
    onPairingDetails: (String, String) -> Unit,
    onSaveAndSyncSettings: (String, String, Int, (String?) -> Unit) -> Unit,
) {
    var vehicle by rememberSaveable(config.vehicleName) { mutableStateOf(config.vehicleName) }
    var profile by rememberSaveable(config.profile) { mutableStateOf(config.profile) }
    var profileOpen by remember { mutableStateOf(false) }
    var test by remember { mutableStateOf<String?>(null) }
    val busy =
        ui.connection == ConnectionState.CONNECTING || ui.connection == ConnectionState.CONNECTED
    val monitoring = ui.isOnline && ui.status?.status == DeviceStatus.MONITOR && ui.telemetryFresh
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (!ui.isOnline) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(192.dp).background(BrandDeep.copy(alpha = .1f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(160.dp)
                                .background(BrandDeep.copy(alpha = .2f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(96.dp).background(BrandBlue, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                FigmaAsset("f6_1499_container1")
                            }
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Hubungkan ke Alat",
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        "Nyalakan Bluetooth dan alat DriveSafe\nlalu tekan tombol di bawah",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Nama Kendaraan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                        DriveSafeTextField(
                            vehicle,
                            { vehicle = it.take(80) },
                            "Contoh: Honda Civic",
                            trailing = { FigmaAsset("f6_1499_container2") },
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Profil Kendaraan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                        Box {
                            Surface(
                                onClick = { profileOpen = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                color = SurfaceSoft,
                                shape = RoundedCornerShape(8.dp),
                                border =
                                    androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        Muted.copy(alpha = .65f),
                                    ),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(profileLabel(profile), modifier = Modifier.weight(1f))
                                    FigmaAsset(
                                        "f6_1499_container3",
                                        description = "Pilih profil kendaraan",
                                    )
                                }
                            }
                            DropdownMenu(profileOpen, { profileOpen = false }) {
                                VehicleProfile.OPTIONS.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(profileLabel(p)) },
                                        onClick = {
                                            profile = p
                                            profileOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            onPairingDetails(vehicle, profile)
                            onScan()
                        },
                        enabled = !busy && ui.connection != ConnectionState.SCANNING,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = CircleShape,
                    ) {
                        Text(
                            if (busy) "MENGHUBUNGKAN…"
                            else if (ui.connection == ConnectionState.SCANNING) "MENCARI ALAT…"
                            else "CARI & HUBUNGKAN"
                        )
                    }
                    if (busy || ui.connection == ConnectionState.SCANNING) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = if (busy) onDisconnect else onStopScan,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Batal")
                        }
                    }
                }
            }
            if (ui.scanResults.isNotEmpty() && !busy) {
                item { Text("Pilih alat DriveSafe", style = MaterialTheme.typography.titleMedium) }
                ui.scanResults.forEach { found ->
                    item(key = found.address) {
                        ScanResultRow(found) {
                            onPairingDetails(vehicle, profile)
                            onConnect(found)
                        }
                    }
                }
            }
        } else {
            item {
                SectionCard("Terhubung: ${ui.deviceName ?: "DriveSafe"}") {
                    Pill("Perangkat siap digunakan", StatusColors.Ok)
                    Text(
                        config.vehicleName.ifBlank { "Kendaraan belum diberi nama" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row {
                        OutlinedButton(onClick = onDisconnect) { Text("Putuskan") }
                        TextButton(onClick = onForget) { Text("Lupakan alat") }
                    }
                }
            }
            item {
                SettingsSection(
                    config,
                    !ui.isSyncing,
                    ui.isSyncing,
                    onSaveSettings,
                    onSaveAndSyncSettings,
                )
            }
            item {
                BalanceSection(
                    ui.deviceConfig,
                    true,
                    monitoring && !ui.isCheckingBalance,
                    ui.isCheckingBalance,
                    onCheckBalance,
                )
            }
            item {
                SectionCard("Kalibrasi sensor") {
                    Text(
                        "Letakkan alat diam di permukaan datar selama kalibrasi.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = onRecalibrate, enabled = monitoring) {
                        Text(
                            if (ui.status?.status == DeviceStatus.CALIB) "Sedang kalibrasi…"
                            else "Kalibrasi ulang"
                        )
                    }
                }
            }
            item {
                SectionCard("Uji perangkat") {
                    Text(
                        "Tes dapat mengirim SMS sungguhan melalui SIM alat. Gunakan kontak milikmu untuk pengujian.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Danger,
                    )
                    OutlinedButton(
                        onClick = { test = "sms" },
                        enabled = monitoring && ui.status?.contactCount != 0,
                    ) {
                        Text("Kirim SMS uji")
                    }
                    OutlinedButton(onClick = { test = "crash" }, enabled = monitoring) {
                        Text("Simulasi kecelakaan")
                    }
                }
            }
        }
        item {
            TextButton(onClick = onSensor, modifier = Modifier.fillMaxWidth()) {
                Text("Buka sensor melalui Wi-Fi ›")
            }
        }
    }
    test?.let { kind ->
        AlertDialog(
            onDismissRequest = { test = null },
            title = { Text(if (kind == "sms") "Kirim SMS uji?" else "Simulasi kecelakaan?") },
            text = {
                Text(
                    if (kind == "sms") "Alat akan mengirim SMS ke kontak utama."
                    else
                        "Alat menjalankan hitung mundur kecelakaan. SMS sungguhan akan dikirim jika alarm tidak dibatalkan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        test = null
                        if (kind == "sms") onTestSms() else onSimulateCrash()
                    }
                ) {
                    Text("Mulai tes")
                }
            },
            dismissButton = { TextButton(onClick = { test = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun ScanResultRow(device: BleDevice, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(device.name ?: "Tanpa nama", style = MaterialTheme.typography.titleMedium)
                Text(
                    device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(signalLabel(device.rssi), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun BalanceSection(
    snapshot: DeviceConfigSnapshot?,
    online: Boolean,
    canCheck: Boolean,
    isChecking: Boolean,
    onCheck: (String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("*888#") }

    SectionCard("Pulsa SIM alat") {
        Text(
            "SMS darurat tidak terkirim kalau pulsa habis, jadi cek sebelum berkendara.",
            style = MaterialTheme.typography.bodyMedium,
        )

        val balance = snapshot?.balanceText.orEmpty()
        if (snapshot != null && balance.isNotBlank()) {
            Text(balance, style = MaterialTheme.typography.titleMedium)
            Text(
                "Dicek ${formatAge(snapshot.balanceAgeSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                if (online) "Belum pernah dicek."
                else "Hubungkan alat untuk melihat hasil terakhir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text("Kode USSD operator", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = code == "*888#",
                onClick = { code = "*888#" },
                label = { Text("Telkomsel") },
            )
            FilterChip(
                selected = code == "*123#",
                onClick = { code = "*123#" },
                label = { Text("Indosat / XL") },
            )
        }
        OutlinedTextField(
            value = code,
            onValueChange = { input ->
                code = input.filter { it.isDigit() || it == '*' || it == '#' }.take(17)
            },
            label = { Text("Kode USSD") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )

        if (isChecking) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                "Menunggu balasan operator, bisa sampai 90 detik…",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            FilledTonalButton(onClick = { onCheck(code) }, enabled = canCheck) { Text("Cek pulsa") }
            if (online && !canCheck) {
                Text(
                    "Hanya bisa saat alat sedang memantau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSection(
    config: DeviceConfig,
    canSend: Boolean,
    isSyncing: Boolean,
    onSave: (String, String, Int, (String?) -> Unit) -> Unit,
    onSaveAndSync: (String, String, Int, (String?) -> Unit) -> Unit,
) {
    var owner by remember(config.owner) { mutableStateOf(config.owner) }
    var profile by remember(config.profile) { mutableStateOf(config.profile) }
    var countdown by
        remember(config.countdownSeconds) { mutableStateOf(config.countdownSeconds.toFloat()) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    SectionCard("Pengaturan") {
        OutlinedTextField(
            value = owner,
            onValueChange = {
                owner = it
                message = null
            },
            label = { Text("Nama pemilik (maks ${BleJsonParser.MAX_OWNER_BYTES} byte UTF-8)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isSyncing,
        )

        Text("Jenis kendaraan", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VehicleProfile.OPTIONS.forEach { option ->
                FilterChip(
                    selected = profile == option,
                    enabled = !isSyncing,
                    onClick = {
                        profile = option
                        message = null
                    },
                    label = { Text(option.replaceFirstChar { it.uppercase() }) },
                )
            }
        }

        Text(
            "Hitung mundur: ${countdown.toInt()} detik",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = countdown,
            enabled = !isSyncing,
            onValueChange = {
                countdown = it
                message = null
            },
            valueRange =
                BleJsonParser.MIN_COUNTDOWN.toFloat()..BleJsonParser.MAX_COUNTDOWN.toFloat(),
        )
        Text(
            "Waktu untuk membatalkan sebelum SMS darurat dikirim.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        message?.let {
            Text(it, color = if (isError) MaterialTheme.colorScheme.error else StatusColors.Ok)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !isSyncing,
                onClick = {
                    onSave(owner, profile, countdown.toInt()) { error ->
                        isError = error != null
                        message = error ?: "Tersimpan di aplikasi. Kirim ke alat agar berlaku."
                    }
                }
            ) {
                Text("Simpan di HP")
            }

            FilledTonalButton(
                onClick = {
                    onSaveAndSync(owner, profile, countdown.toInt()) { error ->
                        isError = error != null
                        message = error ?: "Pengaturan dikonfirmasi alat."
                    }
                },
                enabled = canSend,
            ) {
                Text(if (isSyncing) "Mengirim..." else "Kirim ke alat")
            }
        }
    }
}
