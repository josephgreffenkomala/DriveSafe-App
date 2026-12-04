package com.example.drivesafe.viewmodel

import com.example.drivesafe.ble.BleCommands
import com.example.drivesafe.data.BalanceResult
import com.example.drivesafe.data.SyncResult
import com.example.drivesafe.model.AccidentEvent
import com.example.drivesafe.model.BleDevice
import com.example.drivesafe.model.ConnectionState
import com.example.drivesafe.model.DeviceConfigSnapshot
import com.example.drivesafe.model.DeviceStatus
import com.example.drivesafe.model.DeviceStatusPayload
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Hitung mundur kecelakaan. Non-null hanya saat st == COUNTDOWN. */
data class CountdownUi(
    val secondsLeft: Int,
    /** Durasi awal hitung mundur (untuk lingkaran progres). */
    val totalSeconds: Int,
    /** Firmware menolak CANCEL kurang dari 3 detik setelah deteksi, jadi tombol dikunci dulu. */
    val canCancel: Boolean,
)

/** Kontrak untuk UI. Frontend cukup membaca ini. */
data class DeviceUiState(
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    val deviceName: String? = null,
    val status: DeviceStatusPayload? = null,
    val lastEvent: AccidentEvent? = null,
    val scanResults: List<BleDevice> = emptyList(),
    val needsSync: Boolean = true,
    val isSyncing: Boolean = false,
    val countdown: CountdownUi? = null,
    /** Isi CONFIG yang dibaca dari alat (firmware 1.1.1+). null = belum terbaca. */
    val deviceConfig: DeviceConfigSnapshot? = null,
    val isReadingConfig: Boolean = false,
    val isCheckingBalance: Boolean = false,
    val telemetryFresh: Boolean = false,
    val isCancelling: Boolean = false,
    val cancellationConfirmed: Boolean = false,
) {
    val isOnline: Boolean
        get() = connection == ConnectionState.READY
}

class DeviceViewModel(
    private val repo: com.example.drivesafe.data.BleRepository,
    private val viewModelScope: kotlinx.coroutines.CoroutineScope,
) {

    private val _ui = MutableStateFlow(DeviceUiState())
    val ui: StateFlow<DeviceUiState> = _ui.asStateFlow()

    /** Pesan sekali tampil (snackbar/toast). */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var peakCountdown = 0
    private var wasReady = false

    init {
        viewModelScope.launch {
            while (true) {
                val received = repo.statusReceivedAt.value
                val fresh =
                    received > 0 &&
                        kotlinx.datetime.Clock.System.now().toEpochMilliseconds() - received < 6000
                _ui.update { it.copy(telemetryFresh = fresh && it.isOnline) }
                kotlinx.coroutines.delay(1000)
            }
        }
        viewModelScope.launch {
            repo.connectionState.collect { v ->
                _ui.update {
                    it.copy(
                        connection = v,
                        telemetryFresh =
                            if (v == ConnectionState.READY) it.telemetryFresh else false,
                    )
                }
                if (v != ConnectionState.READY) repo.invalidateSnapshot()

                // Begitu siap, baca isi alat supaya halaman Kontak menampilkan data yang sebenarnya
                val ready = v == ConnectionState.READY
                if (ready && !wasReady) readDeviceConfig(silent = true)
                wasReady = ready
            }
        }
        viewModelScope.launch {
            repo.deviceConfig.collect { v -> _ui.update { it.copy(deviceConfig = v) } }
        }
        viewModelScope.launch {
            repo.deviceName.collect { v -> _ui.update { it.copy(deviceName = v) } }
        }
        viewModelScope.launch {
            repo.status.collect { st ->
                val countdown =
                    if (st == null && _ui.value.countdown != null)
                        _ui.value.countdown?.copy(canCancel = false)
                    else buildCountdown(st)
                val cancelled = st?.status == DeviceStatus.CANCELLED && _ui.value.countdown != null
                _ui.update {
                    it.copy(
                        status = st,
                        countdown = countdown,
                        cancellationConfirmed =
                            if (
                                st?.status == DeviceStatus.COUNTDOWN ||
                                    st?.status == DeviceStatus.ALERT
                            )
                                false
                            else it.cancellationConfirmed || cancelled,
                    )
                }
            }
        }
        viewModelScope.launch {
            repo.lastEvent.collect { v -> _ui.update { it.copy(lastEvent = v) } }
        }
        viewModelScope.launch {
            repo.scanResults.collect { v -> _ui.update { it.copy(scanResults = v) } }
        }
        viewModelScope.launch {
            repo.needsSync.collect { v -> _ui.update { it.copy(needsSync = v) } }
        }
        viewModelScope.launch { repo.messages.collect { _messages.emit(it) } }
    }

    private fun buildCountdown(st: DeviceStatusPayload?): CountdownUi? {

        if (st == null || st.status != DeviceStatus.COUNTDOWN) {
            peakCountdown = 0
            return null
        }

        peakCountdown = maxOf(peakCountdown, st.countdownSeconds)
        val elapsed = peakCountdown - st.countdownSeconds

        return CountdownUi(
            secondsLeft = st.countdownSeconds,
            totalSeconds = peakCountdown,
            canCancel = elapsed >= MIN_CANCEL_ELAPSED_SECONDS,
        )
    }

    // ---------- Koneksi ----------

    fun startScan() {
        val error = repo.startScan()
        if (error != null) launchAction { _messages.emit(error) }
    }

    fun stopScan() = repo.stopScan()

    fun connect(device: BleDevice) {
        launchAction { repo.connect(device) }
    }

    /** Panggil setelah izin Bluetooth diberikan. Sambung ke alat terakhir kalau ada. */
    fun autoConnect() {
        launchAction { repo.autoConnect() }
    }

    fun disconnect() = repo.disconnect()

    fun forgetDevice() {
        launchAction { repo.forgetDevice() }
    }

    // ---------- Kecelakaan ----------

    /** Tombol "SAYA BAIK-BAIK SAJA". */
    fun cancelAlarm() {
        if (_ui.value.isCancelling || !_ui.value.isOnline) return
        _ui.update { it.copy(isCancelling = true) }
        launchAction {
            try {
                val confirmed = repo.cancelAlarm()
                _ui.update {
                    it.copy(cancellationConfirmed = confirmed || it.cancellationConfirmed)
                }
                if (!confirmed)
                    _messages.emit(
                        "Pembatalan belum terkonfirmasi. Tekan tombol fisik di alat untuk membatalkan."
                    )
            } finally {
                _ui.update { it.copy(isCancelling = false) }
            }
        }
    }

    fun dismissCancellation() {
        _ui.update { it.copy(cancellationConfirmed = false) }
    }

    /** Tutup layar notifikasi darurat (juga setelah "Saya baik-baik saja"). */
    fun dismissEvent() = repo.clearEvent()

    // ---------- Baca isi alat ----------

    fun readDeviceConfig(silent: Boolean = false) {

        if (_ui.value.isReadingConfig) return
        _ui.update { it.copy(isReadingConfig = true) }

        launchAction(finish = { _ui.update { it.copy(isReadingConfig = false) } }) {
            val snapshot = repo.refreshDeviceConfig()
            _ui.update { it.copy(isReadingConfig = false) }
            if (snapshot == null && !silent) {
                _messages.emit(
                    "Gagal membaca isi alat. Firmware harus versi 1.1.1 atau lebih baru."
                )
            }
        }
    }

    /** Ambil kontak dan pengaturan dari alat, timpa yang ada di HP. */
    fun importFromDevice() {
        launchAction {
            val ok = repo.importFromDevice()
            _messages.emit(
                if (ok) "Data dari alat dimuat ke aplikasi" else "Gagal membaca isi alat"
            )
        }
    }

    // ---------- Cek pulsa ----------

    /** Hasilnya muncul di [DeviceUiState.deviceConfig] (balanceText, balanceAgeSeconds). */
    fun checkBalance(ussdCode: String) {

        if (_ui.value.isCheckingBalance) return
        _ui.update { it.copy(isCheckingBalance = true) }

        launchAction(finish = { _ui.update { it.copy(isCheckingBalance = false) } }) {
            val message =
                when (val result = repo.checkBalance(ussdCode.trim())) {
                    BalanceResult.Success -> "Pulsa berhasil dicek"
                    BalanceResult.NotConnected -> "Alat belum terhubung"
                    is BalanceResult.Invalid -> result.message
                    BalanceResult.Busy ->
                        "Cek pulsa hanya bisa saat alat sedang memantau (bukan saat kalibrasi atau kejadian)"
                    BalanceResult.WriteFailed -> "Gagal mengirim perintah ke alat. Coba lagi."
                    BalanceResult.Interrupted ->
                        "Cek pulsa di aplikasi dihentikan karena alat mendeteksi kejadian."
                    BalanceResult.NoReply ->
                        "Alat belum memberi hasil. Pastikan SIM punya sinyal dan kodenya sesuai operator, lalu coba lagi."
                }
            _ui.update { it.copy(isCheckingBalance = false) }
            _messages.emit(message)
        }
    }

    // ---------- Sinkronisasi ----------

    fun syncNow() {
        runSync { repo.syncConfig() }
    }

    fun saveSettingsAndSync(
        owner: String,
        profile: String,
        seconds: Int,
        onResult: (String?) -> Unit,
    ) {
        runSync(onResult) { repo.saveSettingsAndSync(owner, profile, seconds) }
    }

    private fun runSync(onResult: (String?) -> Unit = {}, action: suspend () -> SyncResult) {
        if (_ui.value.isSyncing) {
            onResult("Pengiriman sedang berjalan")
            return
        }
        _ui.update { it.copy(isSyncing = true) }
        launchAction(finish = { _ui.update { it.copy(isSyncing = false) } }, onError = onResult) {
            val result = action()
            val message =
                when (result) {
                    SyncResult.Success -> "Tersinkronisasi ke alat"
                    SyncResult.NotConnected -> "Alat belum terhubung. Perubahan tersimpan di HP."
                    is SyncResult.Invalid -> result.message
                    SyncResult.WriteFailed -> "Gagal mengirim ke alat. Coba lagi."
                    SyncResult.NotConfirmed ->
                        "Terkirim, tapi isi CONFIG belum dapat dikonfirmasi. Coba lagi."
                    SyncResult.ContentMismatch ->
                        "Isi alat berbeda dengan aplikasi. Periksa pengaturan lalu kirim ulang."
                }
            onResult(if (result == SyncResult.Success) null else message)
            _messages.emit(message)
        }
    }

    // ---------- Perintah lain ----------

    /** Mengirim SMS BENERAN ke kontak prioritas pertama. */
    fun sendTestSms() = sendSimple(BleCommands.TEST_SMS, "TEST_SMS terkirim ke alat")

    /** Memicu kecelakaan buatan. Alur penuh jalan, termasuk SMS kalau tidak dibatalkan. */
    fun simulateCrash() = sendSimple(BleCommands.SIMCRASH, "SIMCRASH terkirim ke alat")

    fun recalibrate() = sendSimple(BleCommands.RECAL, "RECAL terkirim, jangan gerakkan alat")

    private fun sendSimple(command: String, okMessage: String) {
        launchAction {
            val ok = repo.sendCommand(command)
            _messages.emit(if (ok) okMessage else "Gagal mengirim $command")
        }
    }

    private fun launchAction(
        finish: () -> Unit = {},
        onError: (String) -> Unit = {},
        block: suspend () -> Unit,
    ) =
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "Operasi alat gagal. Coba lagi."
                onError(message)
                _messages.emit(message)
            } finally {
                finish()
            }
        }

    private companion object {
        const val MIN_CANCEL_ELAPSED_SECONDS = 3
    }
}
