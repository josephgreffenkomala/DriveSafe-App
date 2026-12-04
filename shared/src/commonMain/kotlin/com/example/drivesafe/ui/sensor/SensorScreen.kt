package com.example.drivesafe.ui.sensor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drivesafe.sensor.SensorClient
import com.example.drivesafe.ui.components.*
import kotlin.math.*
import kotlinx.coroutines.launch

/** Added for the Wi-Fi prototype; styled with the app's existing reusable components. */
@Composable
fun SensorScreen(client: SensorClient) {
    val state by client.state.collectAsState()
    val savedAddress by client.lastAddress.collectAsState()
    var address by rememberSaveable(savedAddress) { mutableStateOf(savedAddress) }
    var resetting by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.connected) { if (!state.connected) result = null }
    val accent = MaterialTheme.colorScheme.primary
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Sensor langsung",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Sambungkan HP ke Wi-Fi yang sama dengan ESP32.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            SectionCard("Koneksi Wi-Fi") {
                OutlinedTextField(
                    address,
                    { address = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Alamat ESP32") },
                    placeholder = { Text("192.168.1.100") },
                    singleLine = true,
                    enabled = !state.connected && !state.connecting,
                )
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Pill(
                    when {
                        state.connected -> "Terhubung"
                        state.connecting -> "Menghubungkan…"
                        else -> "Offline"
                    },
                    if (state.connected) StatusColors.Ok else StatusColors.Neutral,
                )
                if (state.connected || state.connecting)
                    OutlinedButton(onClick = client::disconnect) { Text("Putuskan") }
                else
                    Button(onClick = { client.connect(address) }, enabled = address.isNotBlank()) {
                        Text("Hubungkan sensor")
                    }
            }
        }
        item {
            SectionCard("Orientasi kendaraan") {
                Canvas(Modifier.fillMaxWidth().height(170.dp)) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val angle = state.gyroZ.toFloat()
                    fun point(x: Float, y: Float) =
                        center +
                            Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
                    val length = size.height * .58f
                    drawLine(
                        accent.copy(alpha = .14f),
                        Offset(20f, center.y),
                        Offset(size.width - 20f, center.y),
                        2f,
                    )
                    drawLine(
                        accent,
                        point(0f, -length / 2),
                        point(0f, length / 2),
                        42f,
                        StrokeCap.Round,
                    )
                    drawLine(
                        Color(0xFF8A8F98),
                        point(-32f, -length * .28f),
                        point(32f, -length * .28f),
                        12f,
                        StrokeCap.Round,
                    )
                    drawLine(
                        Color(0xFF8A8F98),
                        point(-32f, length * .28f),
                        point(32f, length * .28f),
                        12f,
                        StrokeCap.Round,
                    )
                    drawCircle(accent.copy(alpha = .3f), 7f, center)
                }
                Text(
                    if (state.hasGyro && state.connected)
                        "X ${decimal(state.gyroX)}  ·  Y ${decimal(state.gyroY)}  ·  Z ${decimal(state.gyroZ)} rad"
                    else "Menunggu data orientasi"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "Semua", "X" to "X", "Y" to "Y", "Z" to "Z").forEach {
                        (axis, label) ->
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    resetting = true
                                    try {
                                        result =
                                            if (client.reset(axis)) "Orientasi direset"
                                            else "Reset gagal. Coba lagi."
                                    } finally {
                                        resetting = false
                                    }
                                }
                            },
                            enabled = state.connected && !resetting,
                        ) {
                            Text(label)
                        }
                    }
                }
                result?.let { Text(it) }
            }
        }
        item {
            SectionCard("Akselerometer") {
                Text(
                    if (state.connected && state.hasAcceleration)
                        "X ${decimal(state.accX)}   Y ${decimal(state.accY)}   Z ${decimal(state.accZ)} m/s²"
                    else "Menunggu data akselerasi"
                )
                Text(
                    if (state.connected && state.temperature != null)
                        "Suhu sensor ${decimal(state.temperature!!)} °C"
                    else "Suhu sensor —"
                )
            }
        }
        item {
            Text(
                "Mode sensor adalah pratinjau. Perlindungan darurat, SMS, dan pembatalan alarm memerlukan alat dengan firmware BLE DriveSafe.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun decimal(value: Double) = (round(value * 100) / 100).toString()
