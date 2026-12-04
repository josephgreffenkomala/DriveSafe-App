package com.example.drivesafe

import androidx.compose.runtime.Composable
import com.example.drivesafe.ble.BleTransport
import com.example.drivesafe.data.*
import com.example.drivesafe.sensor.SensorClient
import com.example.drivesafe.ui.DriveSafeRoot
import com.example.drivesafe.ui.theme.DriveSafeTheme
import com.example.drivesafe.viewmodel.*
import kotlinx.coroutines.*

class DriveSafeRuntime(val transport: BleTransport, store: PreferenceStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val config = ConfigRepository(store)
    val repository = BleRepository(transport, config)
    val device = DeviceViewModel(repository, scope)
    val contacts = ContactViewModel(config, scope)
    val sensor = SensorClient(scope, store = store)

    fun close() {
        sensor.close()
        transport.stopScan()
        transport.disconnect()
        scope.cancel()
    }
}

@Composable
fun DriveSafeAppContent(runtime: DriveSafeRuntime, onScan: () -> Unit = runtime.device::startScan) {
    DriveSafeTheme { DriveSafeRoot(runtime.device, runtime.contacts, runtime.sensor, onScan) }
}
