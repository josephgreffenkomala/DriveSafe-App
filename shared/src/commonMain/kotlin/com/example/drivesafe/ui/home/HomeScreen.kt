package com.example.drivesafe.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.components.*
import com.example.drivesafe.ui.theme.*
import com.example.drivesafe.viewmodel.DeviceUiState
import kotlinx.coroutines.*

@Composable
fun HomeScreen(
    ui: DeviceUiState,
    config: DeviceConfig,
    needsSync: Boolean,
    onOpenDevice: () -> Unit,
    onOpenContacts: () -> Unit,
    onSync: () -> Unit,
) {
    val st = ui.status
    val live = ui.isOnline && st != null && ui.telemetryFresh
    val primary = config.contacts.minByOrNull { it.priority }
    val uri = LocalUriHandler.current
    var confirmCall by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Surface(
                color = if (ui.isOnline) BrandBlue else Color(0xFFEDEEEF),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 57.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FigmaAsset(if (ui.isOnline) "f5_1066_container" else "f6_1336_container")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Koneksi Perangkat",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ui.isOnline) Color.White else Ink,
                        )
                        Text(
                            when (ui.connection) {
                                ConnectionState.READY ->
                                    "Terhubung ke ${ui.deviceName ?: "DriveSafe"}"
                                ConnectionState.CONNECTING,
                                ConnectionState.CONNECTED -> "Menghubungkan…"
                                else -> "Tidak Terhubung"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (ui.isOnline) Color.White else Ink,
                        )
                    }
                    Box(
                        Modifier.size(8.dp)
                            .clip(CircleShape)
                            .background(if (ui.isOnline) Safe else Ink)
                    )
                }
            }
        }
        item { Text("Info Perangkat", style = MaterialTheme.typography.headlineSmall) }
        if (!live) {
            item {
                Surface(
                    color = SurfaceSoft,
                    shape = RoundedCornerShape(12.dp),
                    border =
                        androidx.compose.foundation.BorderStroke(1.dp, Outline.copy(alpha = .3f)),
                ) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (ui.isOnline) "Menunggu data alat…" else "Tidak Tersedia",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    color = SurfaceSoft,
                    shape = RoundedCornerShape(12.dp),
                    border =
                        androidx.compose.foundation.BorderStroke(1.dp, Outline.copy(alpha = .3f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniMetric("f5_1066_container1", "${st!!.batteryPercent}%", "Baterai alat")
                        MiniMetric(
                            "f5_1066_container2",
                            "${st.gsmSignalPercent}%",
                            "Sinyal seluler",
                        )
                        MiniMetric("f5_1066_margin", "${st.contactCount}", "Kontak pada alat")
                        Surface(color = Muted, shape = RoundedCornerShape(12.dp)) {
                            Column(
                                Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                FigmaAsset("f5_1066_container3")
                                Text(
                                    profileLabel(st.profile),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    StatusTile(
                        "Deteksi",
                        if (st!!.sensorOk) "ON" else "OFF",
                        "f5_1066_margin1",
                        st.sensorOk,
                        Modifier.weight(1f),
                    )
                    StatusTile(
                        "GPS",
                        if (st.gpsFix) "ON" else "OFF",
                        "f5_1066_margin2",
                        st.gpsFix,
                        Modifier.weight(1f),
                    )
                    Surface(
                        Modifier.weight(1f),
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Outline),
                    ) {
                        Column(
                            Modifier.heightIn(min = 110.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FigmaAsset("f5_1066_icon")
                            Text("Kecepatan", style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    st.speedKmh.toInt().toString(),
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(" km/h", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    color = SurfaceSoft,
                    shape = RoundedCornerShape(12.dp),
                    border =
                        androidx.compose.foundation.BorderStroke(1.dp, Outline.copy(alpha = .3f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        FigmaAsset("f5_1066_icon1")
                        Column {
                            Text(
                                "Lokasi",
                                color = BrandBlue,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                if (st!!.gpsFix) "GPS terkunci · ${st.satelliteCount} satelit"
                                else "Menunggu GPS",
                                color = BrandBlue,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
            if (
                st!!.status != DeviceStatus.MONITOR ||
                    !st.sensorOk ||
                    st.gsmSignalPercent == 0 ||
                    st.contactCount == 0
            )
                item {
                    SectionCard("Status alat") {
                        Text(statusLabel(st.status))
                        if (st.contactCount == 0)
                            Text("Belum ada kontak pada alat. Tambahkan lalu simpan kontak.")
                    }
                }
            if (needsSync)
                item {
                    Surface(color = Color(0xFFD7E3FF), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "Pengaturan belum tersinkron",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            TextButton(onClick = onSync, enabled = !ui.isSyncing) {
                                Text(if (ui.isSyncing) "Memeriksa…" else "SIMPAN KE ALAT")
                            }
                        }
                    }
                }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(128.dp)
                            .clip(CircleShape)
                            .background(Danger)
                            .semantics {
                                contentDescription =
                                    "SOS. Tahan 3 detik untuk membuka konfirmasi panggilan kontak darurat"
                                onClick("Buka panggilan darurat") {
                                    confirmCall = true
                                    true
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        coroutineScope {
                                            val hold = launch {
                                                delay(3000)
                                                confirmCall = true
                                            }
                                            tryAwaitRelease()
                                            hold.cancel()
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FigmaAsset("f5_1066_container4")
                            Text(
                                "SOS",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Tekan dan tahan 3 detik untuk menghubungi\nkontak darurat",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = Muted,
                    )
                }
            }
        }
    }
    if (confirmCall)
        AlertDialog(
            onDismissRequest = { confirmCall = false },
            title = { Text("Hubungi kontak darurat") },
            text = {
                Text(
                    if (primary != null) "Buka panggilan ke ${primary.name} (${primary.phone})?"
                    else "Tambahkan kontak darurat terlebih dahulu."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCall = false
                        if (primary != null) runCatching { uri.openUri("tel:${primary.phone}") }
                        else onOpenContacts()
                    }
                ) {
                    Text(if (primary != null) "Buka panggilan" else "Tambah kontak")
                }
            },
            dismissButton = { TextButton(onClick = { confirmCall = false }) { Text("Batal") } },
        )
}

@Composable
private fun MiniMetric(asset: String, value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
    ) {
        FigmaAsset(asset)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StatusTile(
    label: String,
    value: String,
    asset: String,
    good: Boolean,
    modifier: Modifier,
) {
    Surface(
        modifier,
        color = if (good) Color(0xFFF0FDF4) else Color(0xFFFFF4E8),
        shape = RoundedCornerShape(12.dp),
        border =
            androidx.compose.foundation.BorderStroke(
                1.dp,
                if (good) Color(0xFFBBF7D0) else Color(0xFFFFD6A6),
            ),
    ) {
        Column(
            Modifier.heightIn(min = 110.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FigmaAsset(asset)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = if (good) Color(0xFF15803D) else StatusColors.Warn,
            )
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                color = if (good) Safe else StatusColors.Warn,
            )
        }
    }
}

fun profileLabel(profile: String) =
    when (profile) {
        "mobil" -> "Mobil"
        "motor" -> "Motor"
        "sepeda" -> "Sepeda"
        else -> "—"
    }
