@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.drivesafe.ble

import com.example.drivesafe.model.*
import kotlinx.cinterop.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import platform.CoreBluetooth.*
import platform.Foundation.*
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue

/** CoreBluetooth callbacks and all public methods run on the main dispatcher. */
class IosBleTransport :
    NSObject(), BleTransport, CBCentralManagerDelegateProtocol, CBPeripheralDelegateProtocol {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connection = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState = connection.asStateFlow()
    private val received = MutableStateFlow(0L)
    override val statusReceivedAt = received.asStateFlow()
    private val live = MutableStateFlow<DeviceStatusPayload?>(null)
    override val status = live.asStateFlow()
    private val event = MutableStateFlow<AccidentEvent?>(null)
    override val lastEvent = event.asStateFlow()
    private val name = MutableStateFlow<String?>(null)
    override val deviceName = name.asStateFlow()
    private val notice = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val messages = notice.asSharedFlow()
    private val found = MutableStateFlow<List<BleDevice>>(emptyList())
    override val devices = found.asStateFlow()
    private val scanning = MutableStateFlow(false)
    override val isScanning = scanning.asStateFlow()
    private val central = CBCentralManager(this, dispatch_get_main_queue())
    private val peripherals = mutableMapOf<String, CBPeripheral>()
    private val characteristics = mutableMapOf<String, CBCharacteristic>()
    private val subscribed = mutableSetOf<String>()
    private var peripheral: CBPeripheral? = null
    private var target: String? = null
    private var retries = 0
    private var dismissed: Int? = null
    private var scanJob: Job? = null
    private var pendingScan = false
    private var connectJob: Job? = null
    private val operations = Mutex()
    private var read: CompletableDeferred<String?>? = null
    private var readUuid: String? = null
    private val eventRecovery =
        EventRecovery(scope, { readValue(DriveSafeProtocol.EVENT) }) {
            if (it.seq < 0 || it.seq != dismissed) event.value = it
        }
    private var write: CompletableDeferred<Boolean>? = null
    private var writeUuid: String? = null

    override fun centralManagerDidUpdateState(central: CBCentralManager) {
        if (central.state == CBManagerStatePoweredOn) {
            if (pendingScan) {
                startScan()?.let { notice.tryEmit(it) }
            } else target?.let { open(it) }
        } else if (
            central.state != CBManagerStateUnknown && central.state != CBManagerStateResetting
        ) {
            stopScan()
            clearLink()
            connection.value = ConnectionState.ERROR
            notice.tryEmit(
                if (central.state == CBManagerStateUnauthorized)
                    "Izinkan Bluetooth di Pengaturan iPhone"
                else "Nyalakan Bluetooth untuk menghubungkan alat"
            )
        }
    }

    override fun startScan(): String? {
        if (central.state == CBManagerStateUnknown || central.state == CBManagerStateResetting) {
            pendingScan = true
            scanning.value = true
            return null
        }
        if (central.state != CBManagerStatePoweredOn)
            return "Nyalakan dan izinkan Bluetooth di Pengaturan iPhone"
        stopScan()
        found.value = emptyList()
        central.scanForPeripheralsWithServices(null, null)
        scanning.value = true
        scanJob =
            scope.launch {
                delay(15000)
                stopScan()
            }
        return null
    }

    override fun stopScan() {
        pendingScan = false
        scanJob?.cancel()
        central.stopScan()
        scanning.value = false
    }

    @ObjCSignatureOverride
    override fun centralManager(
        central: CBCentralManager,
        didDiscoverPeripheral: CBPeripheral,
        advertisementData: Map<Any?, *>,
        RSSI: NSNumber,
    ) {
        val p = didDiscoverPeripheral
        val advertised = advertisementData[CBAdvertisementDataLocalNameKey] as? String ?: p.name
        val services = advertisementData[CBAdvertisementDataServiceUUIDsKey] as? List<*>
        if (
            advertised?.startsWith("DriveSafe-", true) != true &&
                services?.any {
                    (it as? CBUUID)?.UUIDString?.equals(DriveSafeProtocol.SERVICE, true) == true
                } != true
        )
            return
        val id = p.identifier.UUIDString
        peripherals[id] = p
        found.value =
            (found.value.filterNot { it.address == id } + BleDevice(advertised, id, RSSI.intValue))
                .sortedByDescending { it.rssi }
    }

    override fun connect(address: String) {
        stopScan()
        disconnect()
        target = address
        retries = 0
        open(address)
    }

    private fun open(address: String) {
        if (central.state == CBManagerStateUnknown || central.state == CBManagerStateResetting) {
            connection.value = ConnectionState.CONNECTING
            return
        }
        if (central.state != CBManagerStatePoweredOn) {
            connection.value = ConnectionState.ERROR
            return
        }
        val uuid = NSUUID(UUIDString = address)
        val p =
            peripherals[address]
                ?: uuid?.let {
                    central.retrievePeripheralsWithIdentifiers(listOf(it)).firstOrNull()
                        as? CBPeripheral
                }
        if (p == null) {
            connection.value = ConnectionState.ERROR
            notice.tryEmit("Cari alat lagi untuk menyambungkan")
            return
        }
        peripheral = p
        p.delegate = this
        connection.value = ConnectionState.CONNECTING
        central.connectPeripheral(p, null)
        connectJob?.cancel()
        connectJob =
            scope.launch {
                delay(20000)
                if (connection.value != ConnectionState.READY)
                    fail("Koneksi Bluetooth ke alat habis waktu")
            }
    }

    @ObjCSignatureOverride
    override fun centralManager(central: CBCentralManager, didConnectPeripheral: CBPeripheral) {
        if (didConnectPeripheral != peripheral) return
        name.value = didConnectPeripheral.name
        connection.value = ConnectionState.CONNECTED
        didConnectPeripheral.discoverServices(
            listOf(CBUUID.UUIDWithString(DriveSafeProtocol.SERVICE))
        )
    }

    @ObjCSignatureOverride
    override fun peripheral(peripheral: CBPeripheral, didDiscoverServices: NSError?) {
        if (peripheral != this.peripheral) return
        val service =
            peripheral.services?.filterIsInstance<CBService>()?.find {
                it.UUID.UUIDString.equals(DriveSafeProtocol.SERVICE, true)
            }
        if (didDiscoverServices != null || service == null) {
            fail("Service DriveSafe tidak ditemukan")
            return
        }
        peripheral.discoverCharacteristics(null, service)
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didDiscoverCharacteristicsForService: CBService,
        error: NSError?,
    ) {
        if (peripheral != this.peripheral) return
        if (error != null) {
            fail("Tidak dapat membaca layanan alat")
            return
        }
        didDiscoverCharacteristicsForService.characteristics
            ?.filterIsInstance<CBCharacteristic>()
            ?.forEach { characteristics[it.UUID.UUIDString.lowercase()] = it }
        if (
            listOf(
                    DriveSafeProtocol.CONFIG,
                    DriveSafeProtocol.STATUS,
                    DriveSafeProtocol.EVENT,
                    DriveSafeProtocol.COMMAND,
                )
                .any { it !in characteristics }
        ) {
            fail("Firmware BLE tidak lengkap")
            return
        }
        listOf(DriveSafeProtocol.STATUS, DriveSafeProtocol.EVENT).forEach {
            peripheral.setNotifyValue(true, characteristics.getValue(it))
        }
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didUpdateNotificationStateForCharacteristic: CBCharacteristic,
        error: NSError?,
    ) {
        if (peripheral != this.peripheral) return
        if (error != null || !didUpdateNotificationStateForCharacteristic.isNotifying) {
            fail("Notifikasi darurat tidak dapat diaktifkan")
            return
        }
        subscribed += didUpdateNotificationStateForCharacteristic.UUID.UUIDString.lowercase()
        if (subscribed.containsAll(listOf(DriveSafeProtocol.STATUS, DriveSafeProtocol.EVENT))) {
            retries = 0
            connectJob?.cancel()
            connection.value = ConnectionState.READY
            eventRecovery.refresh()
        }
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didUpdateValueForCharacteristic: CBCharacteristic,
        error: NSError?,
    ) {
        if (peripheral != this.peripheral) return
        val c = didUpdateValueForCharacteristic
        val json = if (error == null) c.value?.toBytes()?.decodeToString() else null
        val uuid = c.UUID.UUIDString.lowercase()
        if (
            uuid == readUuid &&
                (uuid != DriveSafeProtocol.EVENT ||
                    json == null ||
                    json.trim() == "{}" ||
                    BleJsonParser.parseEvent(json) != null)
        ) {
            val pending = read
            read = null
            readUuid = null
            pending?.complete(json)
            return
        }
        when (uuid) {
            DriveSafeProtocol.STATUS ->
                json?.let {
                    BleJsonParser.parseStatus(it)?.let {
                        live.value = it
                        received.value = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
                    }
                }
            DriveSafeProtocol.EVENT -> json?.let(eventRecovery::notification)
        }
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didWriteValueForCharacteristic: CBCharacteristic,
        error: NSError?,
    ) {
        if (
            peripheral != this.peripheral ||
                didWriteValueForCharacteristic.UUID.UUIDString.lowercase() != writeUuid
        )
            return
        val pending = write
        write = null
        writeUuid = null
        pending?.complete(error == null)
    }

    @ObjCSignatureOverride
    override fun centralManager(
        central: CBCentralManager,
        didFailToConnectPeripheral: CBPeripheral,
        error: NSError?,
    ) {
        lost(didFailToConnectPeripheral)
    }

    @ObjCSignatureOverride
    override fun centralManager(
        central: CBCentralManager,
        didDisconnectPeripheral: CBPeripheral,
        error: NSError?,
    ) {
        lost(didDisconnectPeripheral)
    }

    private fun lost(p: CBPeripheral) {
        if (p != peripheral) return
        clearLink()
        val address = target
        if (address == null) {
            connection.value = ConnectionState.DISCONNECTED
            return
        }
        if (retries++ >= 6) {
            connection.value = ConnectionState.ERROR
            notice.tryEmit("Alat terputus. Cari dan hubungkan kembali.")
            return
        }
        connection.value = ConnectionState.CONNECTING
        connectJob =
            scope.launch {
                delay(1000L * retries)
                open(address)
            }
    }

    private fun clearLink() {
        connection.value = ConnectionState.DISCONNECTED
        eventRecovery.reset()
        connectJob?.cancel()
        val pendingRead = read
        val pendingWrite = write
        read = null
        readUuid = null
        write = null
        writeUuid = null
        live.value = null
        name.value = null
        characteristics.clear()
        subscribed.clear()
        dismissed = null
        pendingRead?.complete(null)
        pendingWrite?.complete(false)
    }

    private fun fail(message: String) {
        disconnect()
        connection.value = ConnectionState.ERROR
        notice.tryEmit(message)
    }

    override fun disconnect() {
        target = null
        connectJob?.cancel()
        val old = peripheral
        peripheral = null
        if (old != null) central.cancelPeripheralConnection(old)
        clearLink()
        event.value = null
        connection.value = ConnectionState.DISCONNECTED
    }

    override fun clearEvent() {
        dismissed = event.value?.seq
        event.value = null
    }

    override suspend fun readConfig(): String? = readValue(DriveSafeProtocol.CONFIG)

    private suspend fun readValue(uuid: String): String? =
        operations.withLock {
            val p = peripheral ?: return@withLock null
            val c = characteristics[uuid] ?: return@withLock null
            if (connection.value != ConnectionState.READY) return@withLock null
            val pending = CompletableDeferred<String?>()
            read = pending
            readUuid = uuid
            p.readValueForCharacteristic(c)
            val result = withTimeoutOrNull(5000) { pending.await() }
            if (read === pending) {
                read = null
                readUuid = null
                if (!pending.isCompleted) fail("Pembacaan alat habis waktu. Hubungkan kembali.")
            }
            result
        }

    override suspend fun sendConfig(json: String) = send(DriveSafeProtocol.CONFIG, json)

    override suspend fun sendCommand(command: String) = send(DriveSafeProtocol.COMMAND, command)

    private suspend fun send(uuid: String, text: String): Boolean =
        operations.withLock {
            val p = peripheral ?: return@withLock false
            val c = characteristics[uuid] ?: return@withLock false
            if (connection.value != ConnectionState.READY) return@withLock false
            val bytes = text.encodeToByteArray()
            val size =
                p.maximumWriteValueLengthForType(CBCharacteristicWriteWithResponse)
                    .toInt()
                    .coerceAtLeast(20)
            for (offset in bytes.indices step size) {
                val pending = CompletableDeferred<Boolean>()
                write = pending
                writeUuid = uuid
                p.writeValue(
                    bytes.copyOfRange(offset, minOf(offset + size, bytes.size)).toData(),
                    c,
                    CBCharacteristicWriteWithResponse,
                )
                if (withTimeoutOrNull(5000) { pending.await() } != true) {
                    fail("Pengiriman ke alat gagal. Hubungkan kembali.")
                    return@withLock false
                }
            }
            true
        }
}

private fun ByteArray.toData(): NSData =
    if (isEmpty()) NSData()
    else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

private fun NSData.toBytes(): ByteArray =
    ByteArray(length.toInt()).also {
        if (it.isNotEmpty())
            it.usePinned { p -> platform.posix.memcpy(p.addressOf(0), bytes, length) }
    }
