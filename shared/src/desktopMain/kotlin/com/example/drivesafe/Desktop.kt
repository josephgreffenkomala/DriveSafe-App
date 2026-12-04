package com.example.drivesafe

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.drivesafe.ble.BleTransport
import com.example.drivesafe.data.PreferenceStore
import com.example.drivesafe.model.*
import kotlinx.coroutines.flow.*

/** Desktop visual preview has no radio. Real telemetry remains available over Wi-Fi. */
private class PreviewTransport : BleTransport {
    override val connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val statusReceivedAt = MutableStateFlow(0L)
    override val status = MutableStateFlow<DeviceStatusPayload?>(null)
    override val lastEvent = MutableStateFlow<AccidentEvent?>(null)
    override val deviceName = MutableStateFlow<String?>(null)
    override val messages = MutableSharedFlow<String>()
    override val devices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val isScanning = MutableStateFlow(false)

    override fun startScan() = "Bluetooth tersedia di aplikasi Android dan iOS"

    override fun stopScan() = Unit

    override fun connect(address: String) = Unit

    override fun disconnect() = Unit

    override fun clearEvent() = Unit

    override suspend fun sendConfig(json: String) = false

    override suspend fun sendCommand(command: String) = false

    override suspend fun readConfig(): String? = null
}

private class DesktopStore : PreferenceStore {
    private val prefs = java.util.prefs.Preferences.userRoot().node("drivesafe-preview")

    override fun get(key: String): String? = prefs.get(key, null)

    override fun put(key: String, value: String?) {
        if (value == null) prefs.remove(key) else prefs.put(key, value)
        prefs.flush()
    }
}

fun main() = application {
    val runtime =
        androidx.compose.runtime.remember { DriveSafeRuntime(PreviewTransport(), DesktopStore()) }
    Window(
        onCloseRequest = {
            runtime.close()
            exitApplication()
        },
        title = "DriveSafe · Preview",
        state = rememberWindowState(width = 420.dp, height = 900.dp),
    ) {
        DriveSafeAppContent(runtime)
    }
}
