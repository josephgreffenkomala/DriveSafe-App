@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.drivesafe

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.drivesafe.ble.*
import com.example.drivesafe.data.*
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.emergency.*
import com.example.drivesafe.ui.theme.DriveSafeTheme
import com.example.drivesafe.viewmodel.CountdownUi
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Deterministic design fixtures for exported previews; never used by the mobile entrypoints. */
private class ScreenshotTransport(connected: Boolean) : BleTransport {
    override val connectionState =
        MutableStateFlow(if (connected) ConnectionState.READY else ConnectionState.DISCONNECTED)
    override val statusReceivedAt = MutableStateFlow(System.currentTimeMillis())
    override val status =
        MutableStateFlow<DeviceStatusPayload?>(
            if (connected)
                DeviceStatusPayload(DeviceStatus.MONITOR, 87, true, true, 8, 75, 0f, 3, 0, "motor")
            else null
        )
    override val lastEvent = MutableStateFlow<AccidentEvent?>(null)
    override val deviceName = MutableStateFlow<String?>(if (connected) "DriveSafe-A1" else null)
    override val messages = MutableSharedFlow<String>()
    override val devices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val isScanning = MutableStateFlow(false)

    override fun startScan(): String? = null

    override fun stopScan() = Unit

    override fun connect(address: String) = Unit

    override fun disconnect() = Unit

    override fun clearEvent() = Unit

    override suspend fun sendConfig(json: String) = false

    override suspend fun sendCommand(command: String) = false

    override suspend fun readConfig() =
        """{"dev":"DriveSafe-A1","own":"Olivia","prof":"motor","cd":30,"cnt":3,"max":5,"c":[{"n":"Ayah","p":"+628123456789","pr":1},{"n":"Ibu (Rumah)","p":"+628129876543","pr":2},{"n":"Sari (Adik)","p":"+628130000111","pr":3}]}"""
}

private class ScreenshotStore : PreferenceStore {
    val data = mutableMapOf<String, String>()

    override fun get(key: String) = data[key]

    override fun put(key: String, value: String?) {
        if (value == null) data.remove(key) else data[key] = value
    }
}

fun screenshotMain() =
    runBlocking(Dispatchers.Main) {
        val directory = File("docs/previews").also { it.mkdirs() }
        suspend fun settle(scene: ImageComposeScene) {
            repeat(8) {
                scene.render().close()
                delay(80)
            }
        }
        suspend fun capture(scene: ImageComposeScene, name: String) {
            settle(scene)
            scene.render().use { img ->
                img.encodeToData()!!.use { File(directory, "$name.png").writeBytes(it.bytes) }
            }
        }
        suspend fun tap(scene: ImageComposeScene, x: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y))
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, y))
            settle(scene)
        }
        val store = ScreenshotStore()
        val radio = ScreenshotTransport(true)
        val runtime = DriveSafeRuntime(radio, store)
        runtime.config.replaceAll(
            DeviceConfig(
                "Olivia",
                "motor",
                30,
                listOf(
                    EmergencyContact(name = "Ayah", phone = "+628123456789", priority = 1),
                    EmergencyContact(name = "Ibu (Rumah)", phone = "+628129876543", priority = 2),
                    EmergencyContact(name = "Sari (Adik)", phone = "+628130000111", priority = 3),
                ),
            )
        )
        val scene =
            ImageComposeScene(390, 844, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeAppContent(runtime)
            }
        capture(scene, "home-connected")
        tap(scene, 195f, 812f)
        capture(scene, "contacts")
        tap(scene, 190f, 496f)
        capture(scene, "contacts-edit")
        scene.close()
        radio.statusReceivedAt.value = System.currentTimeMillis()
        val deviceScene =
            ImageComposeScene(390, 1660, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeAppContent(runtime)
            }
        tap(deviceScene, 310f, 1628f)
        capture(deviceScene, "device-settings")
        deviceScene.close()
        val sensorScene =
            ImageComposeScene(390, 1000, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeTheme {
                    androidx.compose.material3.Surface {
                        com.example.drivesafe.ui.sensor.SensorScreen(runtime.sensor)
                    }
                }
            }
        capture(sensorScene, "sensor-offline")
        sensorScene.close()
        runtime.close()
        val offline = DriveSafeRuntime(ScreenshotTransport(false), ScreenshotStore())
        val second =
            ImageComposeScene(390, 844, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeAppContent(offline)
            }
        capture(second, "home-offline")
        tap(second, 310f, 812f)
        capture(second, "pairing")
        second.close()
        offline.close()
        val countdown =
            ImageComposeScene(390, 844, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeTheme {
                    EmergencyScreen(
                        CountdownUi(8, 30, true),
                        null,
                        {},
                        {},
                        false,
                        true,
                        DeviceConfig.DEFAULT,
                    )
                }
            }
        capture(countdown, "countdown")
        countdown.close()
        val details =
            ImageComposeScene(390, 1040, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeTheme {
                    EmergencyScreen(
                        null,
                        AccidentEvent(
                            7,
                            EventPhase.SENT,
                            0,
                            3.72f,
                            0f,
                            0f,
                            0f,
                            0f,
                            1,
                            "Sedang",
                            1,
                            "Benturan Frontal",
                            -7.8,
                            110.3,
                            "",
                        ),
                        {},
                        {},
                        false,
                        true,
                        runtime.config.config.value,
                    )
                }
            }
        capture(details, "incident-details")
        details.close()
        val cancelled =
            ImageComposeScene(390, 878, Density(1f), coroutineContext = coroutineContext) {
                DriveSafeTheme { CancelledScreen {} }
            }
        capture(cancelled, "cancelled")
        cancelled.close()
        println("Saved screenshots to ${directory.absolutePath}")
    }
