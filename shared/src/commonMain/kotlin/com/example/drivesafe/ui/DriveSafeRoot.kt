package com.example.drivesafe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drivesafe.model.DeviceStatus
import com.example.drivesafe.sensor.SensorClient
import com.example.drivesafe.ui.components.FigmaAsset
import com.example.drivesafe.ui.contacts.ContactsScreen
import com.example.drivesafe.ui.device.DeviceScreen
import com.example.drivesafe.ui.emergency.*
import com.example.drivesafe.ui.home.HomeScreen
import com.example.drivesafe.ui.theme.*
import com.example.drivesafe.viewmodel.*

private enum class Tab(val title: String) {
    HOME("Beranda"),
    CONTACTS("Kontak"),
    DEVICE("IoT"),
}

@Composable
fun DriveSafeRoot(
    device: DeviceViewModel,
    contacts: ContactViewModel,
    sensor: SensorClient,
    onScan: () -> Unit,
) {
    val ui by device.ui.collectAsState()
    val config by contacts.config.collectAsState()
    val needsSync by contacts.needsSync.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var editingContacts by rememberSaveable { mutableStateOf(false) }
    var showSensor by rememberSaveable { mutableStateOf(false) }
    var alertDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(ui.status?.status) {
        if (ui.status?.status != DeviceStatus.ALERT) alertDismissed = false
    }
    var showNotifications by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(device) { device.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(contacts) { contacts.messages.collect { snackbar.showSnackbar(it) } }
    Box(Modifier.fillMaxSize().background(PageBackground).safeDrawingPadding()) {
        Scaffold(
            containerColor = PageBackground,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Surface(
                    color = Color(0xFFEFF1F3),
                    shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FigmaAsset("f5_1066_icon2")
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "DriveSafe",
                            color = BrandDeep,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { showNotifications = true }) {
                            FigmaAsset("f5_1066_container5", description = "Notifikasi")
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = Color(0xFFEDEEEF),
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        Tab.entries.forEach { destination ->
                            val selected = tab == destination
                            val asset =
                                when (destination) {
                                    Tab.HOME ->
                                        if (selected) "f5_1066_container6" else "f9_1827_container3"
                                    Tab.CONTACTS ->
                                        if (selected) "f9_1827_container4" else "f5_1066_container7"
                                    Tab.DEVICE ->
                                        if (selected) "f6_1499_container6" else "f5_1066_container8"
                                }
                            Surface(
                                onClick = {
                                    tab = destination
                                    showSensor = false
                                },
                                color = if (selected) BrandBlue else Color.Transparent,
                                shape = RoundedCornerShape(50),
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    FigmaAsset(asset)
                                    Text(
                                        destination.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else Muted,
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (tab) {
                    Tab.HOME ->
                        HomeScreen(
                            ui,
                            config,
                            needsSync,
                            onOpenDevice = { tab = Tab.DEVICE },
                            onOpenContacts = { tab = Tab.CONTACTS },
                            onSync = device::syncNow,
                        )
                    Tab.CONTACTS ->
                        ContactsScreen(
                            ui,
                            config,
                            needsSync,
                            contacts::addContact,
                            contacts::updateContact,
                            contacts::deleteContact,
                            contacts::setPrimary,
                            device::syncNow,
                            device::importFromDevice,
                            { device.readDeviceConfig() },
                            editingContacts,
                            { editingContacts = it },
                        )
                    Tab.DEVICE ->
                        if (showSensor)
                            Column {
                                TextButton(onClick = { showSensor = false }) {
                                    Text("‹ Kembali ke alat")
                                }
                                com.example.drivesafe.ui.sensor.SensorScreen(sensor)
                            }
                        else
                            DeviceScreen(
                                ui,
                                config,
                                onScan,
                                device::stopScan,
                                device::connect,
                                device::disconnect,
                                device::forgetDevice,
                                contacts::saveSettings,
                                device::recalibrate,
                                device::checkBalance,
                                device::sendTestSms,
                                device::simulateCrash,
                                { showSensor = true },
                                contacts::savePairingDetails,
                                device::saveSettingsAndSync,
                            )
                }
            }
        }
        if (
            ui.countdown != null ||
                ui.lastEvent != null ||
                (ui.status?.status == DeviceStatus.ALERT && !alertDismissed)
        ) {
            EmergencyScreen(
                ui.countdown?.let { it.copy(canCancel = it.canCancel && ui.telemetryFresh) },
                ui.lastEvent,
                device::cancelAlarm,
                {
                    alertDismissed = true
                    device.dismissEvent()
                },
                ui.isCancelling,
                ui.isOnline && ui.telemetryFresh,
                config,
            )
        } else if (ui.cancellationConfirmed) {
            CancelledScreen {
                device.dismissCancellation()
                tab = Tab.HOME
            }
        }
    }
    if (showNotifications)
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Notifikasi") },
            text = {
                Text(
                    when {
                        ui.lastEvent != null ->
                            "Ada kejadian dari alat. Buka rincian untuk melihat data yang diterima."
                        !ui.isOnline ->
                            "Alat tidak terhubung. Hubungkan alat untuk menerima status langsung."
                        needsSync ->
                            "Ada pengaturan lokal yang belum dikonfirmasi alat. Simpan ke alat melalui tab IoT."
                        else -> "Belum ada notifikasi baru."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Tutup") }
            },
        )
}
