@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.drivesafe

import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.drivesafe.ble.BleTransport
import com.example.drivesafe.data.PreferenceStore
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.emergency.*
import com.example.drivesafe.ui.theme.DriveSafeTheme
import com.example.drivesafe.viewmodel.CountdownUi
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Video-only fixtures. No Bluetooth, phone calls or SMS are sent. */
private class DemoRadio : BleTransport {
    override val connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val statusReceivedAt = MutableStateFlow(0L)
    override val status = MutableStateFlow<DeviceStatusPayload?>(null)
    override val lastEvent = MutableStateFlow<AccidentEvent?>(null)
    override val deviceName = MutableStateFlow<String?>(null)
    override val messages = MutableSharedFlow<String>()
    override val devices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val isScanning = MutableStateFlow(false)
    var configuration = """{"dev":"DriveSafe-A1","own":"Olivia","prof":"motor","cd":30,"cnt":3,"max":5,"c":[{"n":"Ayah","p":"+628120000001","pr":1},{"n":"Ibu","p":"+628120000002","pr":2},{"n":"Sari","p":"+628120000003","pr":3}]}"""

    override fun startScan(): String? {
        connectionState.value = ConnectionState.SCANNING
        isScanning.value = true
        devices.value = listOf(BleDevice("DriveSafe-A1", "DE:00:00:00:00:A1", -44))
        return null
    }

    override fun stopScan() { isScanning.value = false }
    override fun connect(address: String) {
        isScanning.value = false
        deviceName.value = "DriveSafe-A1"
        connectionState.value = ConnectionState.READY
        refresh()
    }
    fun refresh(speed: Float = 0f) {
        statusReceivedAt.value = System.currentTimeMillis()
        status.value = DeviceStatusPayload(DeviceStatus.MONITOR, 87, true, true, 8, 75, speed, 3, 0, "motor")
    }
    override fun disconnect() { connectionState.value = ConnectionState.DISCONNECTED }
    override fun clearEvent() { lastEvent.value = null }
    override suspend fun sendConfig(json: String): Boolean { configuration = json; return true }
    override suspend fun sendCommand(command: String) = true
    override suspend fun readConfig() = configuration
}

private class DemoStore : PreferenceStore {
    private val entries = mutableMapOf<String, String>()
    override fun get(key: String) = entries[key]
    override fun put(key: String, value: String?) {
        if (value == null) entries.remove(key) else entries[key] = value
    }
}

object DemoCapture {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking(Dispatchers.Main) {
        val output = File("docs/demo/source/screens").also { it.mkdirs() }
        val config = DeviceConfig("Olivia", "motor", 30, listOf(
            EmergencyContact(name = "Ayah", phone = "+628120000001", priority = 1),
            EmergencyContact(name = "Ibu", phone = "+628120000002", priority = 2),
            EmergencyContact(name = "Sari", phone = "+628120000003", priority = 3),
        ), "Motor Olivia")
        val radio = DemoRadio()
        val runtime = DriveSafeRuntime(radio, DemoStore())
        runtime.config.replaceAll(config)
        suspend fun settle(scene: ImageComposeScene) {
            repeat(6) { scene.render().close(); delay(55) }
        }
        suspend fun capture(scene: ImageComposeScene, name: String) {
            radio.statusReceivedAt.value = System.currentTimeMillis()
            settle(scene)
            scene.render().use { frame ->
                frame.encodeToData()!!.use { File(output, "$name.png").writeBytes(it.bytes) }
            }
            println("Captured $name")
        }
        suspend fun tap(scene: ImageComposeScene, x: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(x * 2, y * 2))
            scene.sendPointerEvent(PointerEventType.Release, Offset(x * 2, y * 2))
            settle(scene)
        }
        fun scene(content: @Composable () -> Unit) = ImageComposeScene(
            780, 1688, Density(2f), coroutineContext = coroutineContext, content = content,
        )
        val app = scene { DriveSafeAppContent(runtime) }
        tap(app, 320f, 812f)
        capture(app, "01-pair")
        tap(app, 190f, 620f)
        radio.startScan()
        app.sendPointerEvent(PointerEventType.Scroll, Offset(390f, 1100f), scrollDelta = Offset(0f, 190f))
        capture(app, "02-scan")
        radio.connect("DE:00:00:00:00:A1")
        settle(app)
        app.sendPointerEvent(PointerEventType.Scroll, Offset(390f, 1100f), scrollDelta = Offset(0f, -600f))
        capture(app, "03-settings")
        tap(app, 195f, 812f)
        capture(app, "04-contacts")
        tap(app, 195f, 496f)
        capture(app, "05-contacts-edit")
        tap(app, 80f, 812f)
        radio.refresh()
        capture(app, "06-home")
        for (speed in listOf(18, 27, 34, 42, 45)) {
            radio.refresh(speed.toFloat())
            capture(app, "home-speed-$speed")
        }
        radio.refresh(0f)
        settle(app)
        app.sendPointerEvent(PointerEventType.Press, Offset(195f * 2, 610f * 2))
        repeat(36) { app.render().close(); radio.statusReceivedAt.value = System.currentTimeMillis(); delay(95) }
        app.sendPointerEvent(PointerEventType.Release, Offset(195f * 2, 610f * 2))
        capture(app, "07-sos-confirm")
        app.close()
        val tools = ImageComposeScene(780, 3320, Density(2f), coroutineContext = coroutineContext) {
            DriveSafeAppContent(runtime)
        }
        tap(tools, 320f, 1628f)
        capture(tools, "08-tools-long")
        tools.close()
        var seconds by mutableStateOf(12)
        val emergency = scene { DriveSafeTheme {
            Surface { EmergencyScreen(CountdownUi(seconds, 30, true), null, {}, {}, false, true, config) }
        } }
        for (n in 12 downTo 0) { seconds = n; capture(emergency, "countdown-$n") }
        emergency.close()
        val cancelled = scene { DriveSafeTheme { Surface { CancelledScreen {} } } }
        capture(cancelled, "09-cancelled")
        cancelled.close()
        val incident = scene { DriveSafeTheme { Surface {
            EmergencyScreen(null, AccidentEvent(
                seq = 7, phase = EventPhase.SENT, timestampEpoch = 0,
                gForce = 3.72f, jerk = 0f, rotationRate = 0f, roll = 0f, pitch = 0f,
                severity = 1, severityName = "Sedang", type = 1, typeName = "Benturan Frontal",
                latitude = -7.8, longitude = 110.3, mapUrl = "",
            ), {}, {}, false, true, config)
        } } }
        capture(incident, "10-incident")
        incident.sendPointerEvent(PointerEventType.Scroll, Offset(390f, 1100f), scrollDelta = Offset(0f, 410f))
        capture(incident, "11-incident-status")
        incident.close()
        runtime.close()
        println("Demo captures: ${output.absolutePath}")
    }
}
