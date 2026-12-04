package com.example.drivesafe.ble

import com.example.drivesafe.model.*
import kotlinx.coroutines.flow.*

/** Native adapters own radio state and serialize acknowledged GATT operations. */
interface BleTransport {
    val connectionState: StateFlow<ConnectionState>
    val statusReceivedAt: StateFlow<Long>
    val status: StateFlow<DeviceStatusPayload?>
    val lastEvent: StateFlow<AccidentEvent?>
    val deviceName: StateFlow<String?>
    val messages: SharedFlow<String>
    val devices: StateFlow<List<BleDevice>>
    val isScanning: StateFlow<Boolean>

    fun startScan(): String?

    fun stopScan()

    fun connect(address: String)

    fun disconnect()

    fun clearEvent()

    suspend fun sendConfig(json: String): Boolean

    suspend fun sendCommand(command: String): Boolean

    suspend fun readConfig(): String?
}

object DriveSafeProtocol {
    const val SERVICE = "4f1a0000-9c1e-4a2b-8d33-7b21c0de5afe"
    const val CONFIG = "4f1a0001-9c1e-4a2b-8d33-7b21c0de5afe"
    const val STATUS = "4f1a0002-9c1e-4a2b-8d33-7b21c0de5afe"
    const val EVENT = "4f1a0003-9c1e-4a2b-8d33-7b21c0de5afe"
    const val COMMAND = "4f1a0004-9c1e-4a2b-8d33-7b21c0de5afe"
}

object BleCommands {
    const val CANCEL = "CANCEL"
    const val TEST_SMS = "TEST_SMS"
    const val RECAL = "RECAL"
    const val SIMCRASH = "SIMCRASH"
    const val CLEARCON = "CLEARCON"

    fun pulsa(ussdCode: String) = "PULSA $ussdCode"
}
