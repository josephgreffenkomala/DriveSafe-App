@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.drivesafe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.drivesafe.ble.BleTransport
import com.example.drivesafe.data.PreferenceStore
import com.example.drivesafe.model.*
import com.example.drivesafe.sensor.SensorState
import com.example.drivesafe.ui.emergency.*
import com.example.drivesafe.ui.theme.DriveSafeTheme
import com.example.drivesafe.viewmodel.CountdownUi
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Export fixtures only. No Bluetooth, network, dialer, SMS or real device actions. */
private class ExportRadio(online: Boolean = true) : BleTransport {
    override val connectionState = MutableStateFlow(if (online) ConnectionState.READY else ConnectionState.DISCONNECTED)
    override val statusReceivedAt = MutableStateFlow(System.currentTimeMillis())
    override val status = MutableStateFlow<DeviceStatusPayload?>(null)
    override val lastEvent = MutableStateFlow<AccidentEvent?>(null)
    override val deviceName = MutableStateFlow<String?>(if (online) "DriveSafe-A1" else null)
    override val messages = MutableSharedFlow<String>()
    override val devices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val isScanning = MutableStateFlow(false)
    var configuration = """{"dev":"DriveSafe-A1","own":"Olivia","prof":"motor","cd":30,"cnt":3,"max":5,"bal":"Sisa pulsa Rp25.000","balage":60,"c":[{"n":"Ayah","p":"+628120000001","pr":1},{"n":"Ibu","p":"+628120000002","pr":2},{"n":"Sari","p":"+628120000003","pr":3}]}"""
    init { if (online) refresh() }
    fun refresh() {
        statusReceivedAt.value = System.currentTimeMillis()
        if (connectionState.value == ConnectionState.READY && status.value == null)
            status.value = DeviceStatusPayload(DeviceStatus.MONITOR, 87, true, true, 8, 75, 0f, 3, 0, "motor")
    }
    override fun startScan(): String? {
        connectionState.value = ConnectionState.SCANNING
        isScanning.value = true
        devices.value = listOf(BleDevice("DriveSafe-A1", "DE:00:00:00:00:A1", -44))
        return null
    }
    override fun stopScan() { isScanning.value = false }
    override fun connect(address: String) {}
    override fun disconnect() {}
    override fun clearEvent() { lastEvent.value = null }
    override suspend fun sendConfig(json: String) = true
    override suspend fun sendCommand(command: String) = true
    override suspend fun readConfig() = configuration
}

private class ExportStore : PreferenceStore {
    private val values = mutableMapOf("sensor_address" to "192.168.1.100")
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}

/** Android portrait canvas: 1080 × 2400 pixels, approximately 411 × 914 dp. */
@Composable
private fun AndroidFrame(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFFF8F9FA))) {
        Row(
            Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("9:41", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF202124))
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.size(52.dp, 14.dp)) {
                val u = size.height / 14f
                val ink = Color(0xFF202124)
                repeat(4) { i -> drawRect(ink, Offset((i * 3.5f) * u, (11 - i * 2f) * u), androidx.compose.ui.geometry.Size(2.5f * u, (3 + i * 2f) * u)) }
                drawArc(ink, 220f, 100f, false, Offset(18f * u, 1f * u), androidx.compose.ui.geometry.Size(12f * u, 12f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(1.7f * u))
                drawCircle(ink, 1.4f * u, Offset(24f * u, 11f * u))
                drawRoundRect(ink, Offset(35f * u, 3f * u), androidx.compose.ui.geometry.Size(14f * u, 8f * u), CornerRadius(u))
                drawRect(ink, Offset(49f * u, 5f * u), androidx.compose.ui.geometry.Size(1.8f * u, 4f * u))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(112.dp).height(4.dp).background(Color(0xFF202124), androidx.compose.foundation.shape.CircleShape))
        }
    }
}

object InterfaceExport {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking(Dispatchers.Main) {
        val output = File("docs/interfaces/android/png").also { it.mkdirs() }
        val scale = 2.625f
        val width = 1080 / scale
        val height = 2400 / scale
        val config = DeviceConfig("Olivia", "motor", 30, listOf(
            EmergencyContact(name = "Ayah", phone = "+628120000001", priority = 1),
            EmergencyContact(name = "Ibu", phone = "+628120000002", priority = 2),
            EmergencyContact(name = "Sari", phone = "+628120000003", priority = 3),
        ), "Motor Olivia")
        var radio = ExportRadio()
        var runtime = DriveSafeRuntime(radio, ExportStore()).also { it.config.replaceAll(config) }
        fun scene(content: @Composable () -> Unit) = ImageComposeScene(1080, 2400, Density(scale), coroutineContext = coroutineContext) {
            DriveSafeTheme { AndroidFrame(content) }
        }
        suspend fun settle(s: ImageComposeScene) {
            repeat(7) { radio.refresh(); s.render(System.nanoTime()).close(); delay(65) }
        }
        fun nodes(s: ImageComposeScene): List<SemanticsNode> {
            fun field(value: Any, name: String): Any? = value.javaClass.getDeclaredField(name).let { it.isAccessible = true; it.get(value) }
            val compose = field(s, "scene")!!
            val owners = listOf(field(compose, "mainOwner")!!) + (field(compose, "layers") as List<*>).map { field(it!!, "owner")!! }
            fun walk(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap { walk(it) }
            return owners.flatMap { owner ->
                val semantics = owner.javaClass.getMethod("getSemanticsOwner").invoke(owner) as SemanticsOwner
                walk(semantics.rootSemanticsNode)
            }
        }
        fun matches(node: SemanticsNode, label: String) =
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true
        suspend fun click(s: ImageComposeScene, label: String) {
            var node = nodes(s).firstOrNull { matches(it, label) } ?: error("Missing control: $label")
            while (node.config.getOrNull(SemanticsActions.OnClick)?.action == null) node = node.parent ?: error("Not clickable: $label")
            check(node.config[SemanticsActions.OnClick].action!!.invoke()) { "Click rejected: $label" }
            settle(s)
        }
        suspend fun capture(s: ImageComposeScene, name: String) {
            settle(s)
            s.render(System.nanoTime()).use { frame -> frame.encodeToData()!!.use { File(output, "$name.png").writeBytes(it.bytes) } }
            println("Exported $name")
        }
        suspend fun tap(s: ImageComposeScene, x: Float, y: Float) {
            s.sendPointerEvent(PointerEventType.Press, Offset(x * scale, y * scale))
            s.sendPointerEvent(PointerEventType.Release, Offset(x * scale, y * scale))
            settle(s)
        }
        suspend fun scroll(s: ImageComposeScene, dp: Float) {
            val node = nodes(s).first { it.config.getOrNull(SemanticsActions.ScrollBy)?.action != null }
            node.config[SemanticsActions.ScrollBy].action!!.invoke(0f, dp * scale)
            settle(s)
        }
        suspend fun focus(s: ImageComposeScene, label: String) {
            repeat(12) {
                val node = nodes(s).firstOrNull { matches(it, label) }
                if (node != null) {
                    scroll(s, node.positionInRoot.y / scale - 110f)
                    return
                }
                scroll(s, 320f)
            }
            error("Cannot reveal $label")
        }
        var app = scene { DriveSafeAppContent(runtime) }
        capture(app, "01-dashboard-monitoring")
        tap(app, width - 48, 54f)
        capture(app, "02-notifications")
        tap(app, 205f, 160f)
        // Dismiss by clicking the scrim outside the dialog.
        scroll(app, 190f)
        app.sendPointerEvent(PointerEventType.Press, Offset(width * .5f * scale, 625f * scale))
        repeat(34) { radio.refresh(); app.render(System.nanoTime()).close(); delay(100) }
        app.sendPointerEvent(PointerEventType.Release, Offset(width * .5f * scale, 625f * scale))
        capture(app, "03-sos-call-confirmation")
        app.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width * .5f, height - 57f)
        capture(app, "04-emergency-contacts")
        tap(app, 200f, 518f)
        capture(app, "05-add-contact")
        click(app, "Ibu")
        capture(app, "06-edit-contact-priority")
        app.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width * .5f, height - 57f)
        tap(app, 200f, 518f)
        click(app, "Hapus Ayah")
        capture(app, "07-delete-contact-confirmation")
        app.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width * .5f, height - 57f)
        click(app, "TAMBAH/EDIT KONTAK")
        focus(app, "Sinkronisasi kontak")
        capture(app, "08-sync-and-read-device-contacts")
        app.close()
        // A differing device snapshot reveals the actual import confirmation.
        radio.configuration = radio.configuration.replace("\"own\":\"Olivia\"", "\"own\":\"Olivia Alat\"")
        runtime.device.readDeviceConfig()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width * .5f, height - 57f)
        focus(app, "Sinkronisasi kontak")
        click(app, "Gunakan data dari alat")
        capture(app, "09-import-device-configuration")
        app.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width - 66f, height - 57f)
        capture(app, "10-vehicle-owner-countdown-settings")
        focus(app, "Pulsa SIM alat")
        capture(app, "11-sim-balance-ussd")
        focus(app, "Kalibrasi sensor")
        capture(app, "12-sensor-calibration")
        focus(app, "Uji perangkat")
        click(app, "Kirim SMS uji")
        capture(app, "13-test-sms-confirmation")
        app.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width - 66f, height - 57f)
        focus(app, "Uji perangkat")
        click(app, "Simulasi kecelakaan")
        capture(app, "14-accident-simulation-confirmation")
        app.close()
        // Standalone emergency screens use the shipped production composables.
        val emergency = scene { EmergencyScreen(CountdownUi(12, 30, true), null, {}, {}, false, true, config) }
        capture(emergency, "15-accident-countdown-cancel")
        emergency.close()
        val cancelled = scene { CancelledScreen {} }
        capture(cancelled, "16-cancellation-confirmed")
        cancelled.close()
        val event = AccidentEvent(7, EventPhase.SENT, 0, 3.72f, 0f, 0f, 0f, 0f, 1, "Sedang", 1, "Benturan Frontal", -7.8, 110.3, "")
        val incident = scene { EmergencyScreen(null, event, {}, {}, false, true, config) }
        capture(incident, "17-incident-details-and-location")
        scroll(incident, 540f)
        capture(incident, "18-emergency-sending-status")
        incident.close()
        app = scene { DriveSafeAppContent(runtime) }
        tap(app, width - 66f, height - 57f)
        focus(app, "Buka sensor melalui Wi-Fi ›")
        click(app, "Buka sensor melalui Wi-Fi ›")
        capture(app, "19-wifi-sensor-connection")
        app.close()
        @Suppress("UNCHECKED_CAST")
        val sensorFlow = runtime.sensor.javaClass.getDeclaredField("mutable").let { field ->
            field.isAccessible = true
            field.get(runtime.sensor) as MutableStateFlow<SensorState>
        }
        sensorFlow.value = SensorState(connected = true, gyroX = .04, gyroY = -.02, gyroZ = .28, accX = .12, accY = -.08, accZ = 9.81, temperature = 29.6, hasGyro = true, hasAcceleration = true)
        val sensor = scene { com.example.drivesafe.ui.sensor.SensorScreen(runtime.sensor) }
        capture(sensor, "20-live-sensors-and-axis-reset")
        sensor.close()
        runtime.close()
        radio = ExportRadio(false)
        runtime = DriveSafeRuntime(radio, ExportStore()).also { it.config.replaceAll(config) }
        app = scene { DriveSafeAppContent(runtime) }
        capture(app, "21-dashboard-offline")
        tap(app, width - 66f, height - 57f)
        capture(app, "22-bluetooth-pairing")
        radio.startScan()
        scroll(app, 230f)
        capture(app, "23-bluetooth-scan-results")
        app.close()
        runtime.close()
        println("PNG interfaces: ${output.absolutePath}")
    }
}
