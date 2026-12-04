package com.example.drivesafe.data

import com.example.drivesafe.ble.BleCommands
import com.example.drivesafe.ble.BleJsonParser
import com.example.drivesafe.ble.BleTransport
import com.example.drivesafe.model.AccidentEvent
import com.example.drivesafe.model.BleDevice
import com.example.drivesafe.model.ConnectionState
import com.example.drivesafe.model.DeviceConfig
import com.example.drivesafe.model.DeviceConfigSnapshot
import com.example.drivesafe.model.DeviceStatus
import com.example.drivesafe.model.DeviceStatusPayload
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

sealed interface SyncResult {
    object Success : SyncResult

    object NotConnected : SyncResult

    data class Invalid(val message: String) : SyncResult

    object WriteFailed : SyncResult

    object NotConfirmed : SyncResult

    /**
     * Tulisan diterima, tapi isi yang dibaca balik dari alat tidak sama (misal ada nomor yang
     * ditolak diam-diam).
     */
    object ContentMismatch : SyncResult
}

sealed interface BalanceResult {
    object Success : BalanceResult

    object NotConnected : BalanceResult

    data class Invalid(val message: String) : BalanceResult

    /** Firmware hanya menjalankan cek pulsa saat state MONITOR. */
    object Busy : BalanceResult

    object WriteFailed : BalanceResult

    /** App polling stops when STATUS reports an incident. */
    object Interrupted : BalanceResult

    /**
     * Perintah diterima tapi tidak ada hasil baru dalam batas waktu (SIM tanpa sinyal/pulsa, USSD
     * gagal).
     */
    object NoReply : BalanceResult
}

/** Penghubung BLE + penyimpanan lokal. ViewModel hanya bicara ke kelas ini. */
class BleRepository(
    private val bleManager: BleTransport,
    private val configRepository: ConfigRepository,
    private val nowMillis: () -> Long = defaultMonotonicClock(),
) {

    // ---------- Yang diamati UI ----------

    val scanResults: StateFlow<List<BleDevice>> = bleManager.devices

    /** SCANNING hanya ditampilkan kalau memang belum/tidak sedang tersambung. */
    val connectionState: Flow<ConnectionState> =
        combine(bleManager.connectionState, bleManager.isScanning) { connection, scanning ->
            val idle =
                connection == ConnectionState.DISCONNECTED || connection == ConnectionState.ERROR
            if (scanning && idle) ConnectionState.SCANNING else connection
        }

    val statusReceivedAt = bleManager.statusReceivedAt

    fun invalidateSnapshot() {
        _deviceConfig.value = null
    }

    val status: StateFlow<DeviceStatusPayload?> = bleManager.status
    val lastEvent: StateFlow<AccidentEvent?> = bleManager.lastEvent
    val deviceName: StateFlow<String?> = bleManager.deviceName
    val messages: SharedFlow<String> = bleManager.messages
    val needsSync: Flow<Boolean> = configRepository.needsSync

    /** Isi CONFIG yang terakhir dibaca dari alat. null = belum pernah terbaca di sambungan ini. */
    private val _deviceConfig = MutableStateFlow<DeviceConfigSnapshot?>(null)
    /**
     * Hanya berlaku selama tersambung: begitu putus, isi alat tidak boleh tampil seolah masih
     * terbaca.
     */
    val deviceConfig: Flow<DeviceConfigSnapshot?> =
        combine(bleManager.connectionState, _deviceConfig) { connection, snapshot ->
            if (connection == ConnectionState.READY) snapshot else null
        }

    // ---------- Koneksi ----------

    /** @return null kalau scan jalan, atau pesan error. */
    fun startScan(): String? = bleManager.startScan()

    fun stopScan() = bleManager.stopScan()

    suspend fun connect(device: BleDevice) {
        bleManager.stopScan()

        // Alat lain: buang sisa data alat sebelumnya (isi alat dan kejadian lama)
        val previous = configRepository.lastDeviceAddress.first()
        if (previous != device.address) {
            _deviceConfig.value = null
            bleManager.clearEvent()
        }

        configRepository.setLastDevice(device.address)
        bleManager.connect(device.address)
    }

    /** Sambung ke alat terakhir tanpa scan. false kalau belum pernah ada. */
    suspend fun autoConnect(): Boolean {
        val address = configRepository.lastDeviceAddress.first() ?: return false
        bleManager.connect(address)
        return true
    }

    fun disconnect() {
        bleManager.disconnect()
        _deviceConfig.value = null
    }

    suspend fun forgetDevice() {
        disconnect()
        configRepository.clearLastDevice()
    }

    /** Tutup layar notifikasi darurat. */
    fun clearEvent() = bleManager.clearEvent()

    // ---------- Baca konfigurasi dari alat ----------

    /**
     * Baca CONFIG dari alat. null kalau gagal -- termasuk firmware lama yang characteristic
     * CONFIG-nya belum bisa dibaca (firmware < 1.1.1).
     */
    suspend fun refreshDeviceConfig(): DeviceConfigSnapshot? {
        if (bleManager.connectionState.value != ConnectionState.READY) return null
        val json = bleManager.readConfig() ?: return null
        if (bleManager.connectionState.value != ConnectionState.READY) return null
        val snapshot = BleJsonParser.parseConfig(json) ?: return null
        configRepository.reconcileDeviceConfig(snapshot)
        _deviceConfig.value = snapshot
        return snapshot
    }

    /** Jadikan isi alat sebagai isi lokal (menimpa kontak dan pengaturan di HP). */
    suspend fun importFromDevice(): Boolean {
        val snapshot = refreshDeviceConfig() ?: return false
        val local = configRepository.currentConfig()
        configRepository.replaceAll(snapshot.toDeviceConfig(local))
        return true
    }

    // ---------- Perintah ----------

    suspend fun sendCommand(command: String): Boolean = bleManager.sendCommand(command)

    /**
     * Firmware tidak membalas perintah. Efek CANCEL dibuktikan lewat STATUS: `st` harus berubah
     * dari COUNTDOWN ke CANCELLED dalam ~1 detik.
     *
     * @return true kalau pembatalan terkonfirmasi.
     */
    suspend fun cancelAlarm(): Boolean {
        if (bleManager.status.value?.status != DeviceStatus.COUNTDOWN) return false
        if (!bleManager.sendCommand(BleCommands.CANCEL)) return false

        val confirmed =
            withTimeoutOrNull(CANCEL_CONFIRM_TIMEOUT_MS) {
                bleManager.status.first { it?.status == DeviceStatus.CANCELLED }
            }
        return confirmed != null
    }

    // ---------- Sinkronisasi ----------

    /** Send a complete configuration and confirm its exact contents by reading CONFIG back. */
    private val syncLock = kotlinx.coroutines.sync.Mutex()

    suspend fun saveSettingsAndSync(owner: String, profile: String, seconds: Int): SyncResult {
        configRepository.saveSettings(owner, profile, seconds)?.let {
            return SyncResult.Invalid(it)
        }
        return syncConfig()
    }

    suspend fun syncConfig(): SyncResult {
        if (!syncLock.tryLock()) return SyncResult.WriteFailed
        try {
            return syncConfigLocked()
        } finally {
            syncLock.unlock()
        }
    }

    private suspend fun syncConfigLocked(): SyncResult {

        if (bleManager.connectionState.value != ConnectionState.READY) {
            return SyncResult.NotConnected
        }

        val config = configRepository.currentConfig()

        val json =
            BleJsonParser.buildConfigJson(config).getOrElse {
                return SyncResult.Invalid(it.message ?: "Konfigurasi tidak valid")
            }

        if (!bleManager.sendConfig(json)) return SyncResult.WriteFailed

        return when (verifyByReadBack(config)) {
            Verification.MATCH -> {
                configRepository.markSynced(config)
                SyncResult.Success
            }
            Verification.MISMATCH -> SyncResult.ContentMismatch
            Verification.UNREADABLE -> SyncResult.NotConfirmed
        }
    }

    private enum class Verification {
        MATCH,
        MISMATCH,
        UNREADABLE,
    }

    private suspend fun verifyByReadBack(config: DeviceConfig): Verification {
        var readable = false
        // Retry transient unreadable or not-yet-updated CONFIG values.
        repeat(READ_BACK_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(READ_BACK_RETRY_DELAY_MS)
            val snapshot = refreshDeviceConfig()
            if (snapshot != null) {
                readable = true
                if (snapshot.matches(config)) return Verification.MATCH
            }
            if (bleManager.connectionState.value != ConnectionState.READY)
                return Verification.UNREADABLE
        }
        return if (readable) Verification.MISMATCH else Verification.UNREADABLE
    }

    // ---------- Cek pulsa ----------

    /**
     * Kirim `PULSA <kode>` lalu baca CONFIG berkala sampai `bal` berisi hasil BARU. USSD memakan
     * waktu sampai ~90 detik termasuk registrasi modem; hasil dikenali dari `balage` (umur hasil,
     * detik): hasil baru pasti lebih muda dari waktu sejak perintah dikirim. Selama USSD jalan,
     * STATUS dari alat bisa berhenti sebentar; itu normal.
     */
    suspend fun checkBalance(ussdCode: String): BalanceResult {

        if (bleManager.connectionState.value != ConnectionState.READY)
            return BalanceResult.NotConnected

        BleJsonParser.validateUssd(ussdCode)?.let {
            return BalanceResult.Invalid(it)
        }

        if (bleManager.status.value?.status != DeviceStatus.MONITOR) return BalanceResult.Busy

        val previous = refreshDeviceConfig()
        val sentAt = nowMillis()
        if (!bleManager.sendCommand(BleCommands.pulsa(ussdCode))) return BalanceResult.WriteFailed

        while ((nowMillis() - sentAt) < BALANCE_TIMEOUT_MS) {
            delay(BALANCE_POLL_MS)
            if (bleManager.connectionState.value != ConnectionState.READY)
                return BalanceResult.NotConnected

            // Prioritize the emergency screen when the device reports an incident.
            val current = bleManager.status.value?.status
            if (
                current == DeviceStatus.VERIFY ||
                    current == DeviceStatus.COUNTDOWN ||
                    current == DeviceStatus.ALERT
            ) {
                return BalanceResult.Interrupted
            }

            val snapshot = refreshDeviceConfig() ?: continue
            val elapsedSeconds = ((nowMillis() - sentAt) / 1000)
            if (
                snapshot.balanceText.isNotBlank() &&
                    snapshot.balanceAgeSeconds <= elapsedSeconds + 2 &&
                    (previous == null ||
                        previous.balanceText.isBlank() ||
                        snapshot.balanceText != previous.balanceText ||
                        snapshot.balanceAgeSeconds + 1 <
                            previous.balanceAgeSeconds + elapsedSeconds)
            ) {
                return BalanceResult.Success
            }
        }
        return BalanceResult.NoReply
    }

    private companion object {
        const val BALANCE_TIMEOUT_MS = 90_000L
        const val BALANCE_POLL_MS = 3_000L
        const val CANCEL_CONFIRM_TIMEOUT_MS = 4_000L
        const val READ_BACK_ATTEMPTS = 4
        const val READ_BACK_RETRY_DELAY_MS = 600L
    }
}

private fun defaultMonotonicClock(): () -> Long {
    val start = TimeSource.Monotonic.markNow()
    return { start.elapsedNow().inWholeMilliseconds }
}
