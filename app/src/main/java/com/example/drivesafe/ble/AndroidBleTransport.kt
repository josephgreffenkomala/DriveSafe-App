package com.example.drivesafe.ble

import android.content.Context

class AndroidBleTransport(context: Context) : BleTransport {
    private val manager = BleManager(context)
    private val scanner = BleScanner(context)
    override val connectionState = manager.connectionState
    override val statusReceivedAt = manager.statusReceivedAt
    override val status = manager.status
    override val lastEvent = manager.lastEvent
    override val deviceName = manager.deviceName
    override val messages = manager.messages
    override val devices = scanner.devices
    override val isScanning = scanner.isScanning

    override fun startScan() = scanner.startScan()

    override fun stopScan() = scanner.stopScan()

    override fun connect(address: String) {
        scanner.stopScan()
        manager.connect(address)
    }

    override fun disconnect() = manager.disconnect()

    override fun clearEvent() = manager.clearEvent()

    override suspend fun sendConfig(json: String) = manager.sendConfig(json)

    override suspend fun sendCommand(command: String) = manager.sendCommand(command)

    override suspend fun readConfig() = manager.readConfig()
}
