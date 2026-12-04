package com.example.drivesafe.ble

import java.util.UUID

object BleConstants {

    const val DEVICE_NAME_PREFIX = "DriveSafe-"

    // Panduan firmware: requestMtu(247) sebelum discover service
    const val REQUESTED_MTU = 247

    // Buffer perintah di firmware 23 byte: "PULSA " (6) + kode USSD, jadi kode maksimal 17 karakter
    const val MAX_USSD_LENGTH = 17

    val SERVICE_UUID: UUID = UUID.fromString(DriveSafeProtocol.SERVICE)

    // WRITE  - app -> alat (JSON: owner, profile, countdown, contacts)
    val CONFIG_CHARACTERISTIC_UUID: UUID = UUID.fromString(DriveSafeProtocol.CONFIG)

    // NOTIFY - alat -> app, tiap 1 detik (JSON status)
    val STATUS_CHARACTERISTIC_UUID: UUID = UUID.fromString(DriveSafeProtocol.STATUS)

    // NOTIFY - alat -> app, hanya saat kecelakaan (JSON event)
    val EVENT_CHARACTERISTIC_UUID: UUID = UUID.fromString(DriveSafeProtocol.EVENT)

    // WRITE  - app -> alat (teks biasa, bukan JSON)
    val CMD_CHARACTERISTIC_UUID: UUID = UUID.fromString(DriveSafeProtocol.COMMAND)

    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}
