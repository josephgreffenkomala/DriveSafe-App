@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.drivesafe

import com.example.drivesafe.ble.*
import com.example.drivesafe.data.*
import com.example.drivesafe.model.*
import com.example.drivesafe.sensor.*
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.*

internal class MemoryStore : PreferenceStore {
    private val data = mutableMapOf<String, String>()

    override fun get(key: String) = data[key]

    override fun put(key: String, value: String?) {
        if (value == null) data.remove(key) else data[key] = value
    }
}

internal fun contact(name: String = "Ayah", phone: String = "+628123456789", priority: Int = 1) =
    EmergencyContact(name = name, phone = phone, priority = priority)

internal fun config(contacts: List<EmergencyContact> = listOf(contact())) =
    DeviceConfig("Olivia", "motor", 30, contacts)

internal fun status(state: DeviceStatus = DeviceStatus.MONITOR, cd: Int = 0) =
    DeviceStatusPayload(state, 87, true, true, 8, 75, 0f, 1, cd, "motor")

internal fun readback(c: DeviceConfig, balance: String = "", age: Int = 0) =
    buildJsonObject {
            put("dev", "DriveSafe-A1")
            put("own", c.owner)
            put("prof", c.profile)
            put("cd", c.countdownSeconds)
            put("cnt", c.contacts.size)
            put("max", 5)
            put("bal", balance)
            put("balage", age)
            putJsonArray("c") {
                c.contacts.forEach { x ->
                    addJsonObject {
                        put("n", x.name)
                        put("p", x.phone)
                        put("pr", x.priority)
                    }
                }
            }
        }
        .toString()

internal class FakeTransport : BleTransport {
    override val connectionState = MutableStateFlow(ConnectionState.READY)
    override val statusReceivedAt = MutableStateFlow(0L)
    override val status = MutableStateFlow<DeviceStatusPayload?>(status())
    override val lastEvent = MutableStateFlow<AccidentEvent?>(null)
    override val deviceName = MutableStateFlow<String?>("DriveSafe-A1")
    override val messages = MutableSharedFlow<String>()
    override val devices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val isScanning = MutableStateFlow(false)
    var snapshot: String? = null
    var onRead: () -> String? = { snapshot }
    var writeOk = true
    val commands = mutableListOf<String>()
    val configs = mutableListOf<String>()
    var onCommand: (String) -> Unit = {}

    override fun startScan(): String? = null

    override fun stopScan() = Unit

    override fun connect(address: String) = Unit

    override fun disconnect() {
        connectionState.value = ConnectionState.DISCONNECTED
    }

    override fun clearEvent() {
        lastEvent.value = null
    }

    override suspend fun sendConfig(json: String): Boolean {
        configs += json
        return writeOk
    }

    override suspend fun sendCommand(command: String): Boolean {
        commands += command
        onCommand(command)
        return writeOk
    }

    override suspend fun readConfig() = onRead()
}

class ProtocolTest {
    @Test
    fun wireKeysAndOrderingMatchFirmware() {
        val c =
            config(listOf(contact("Ibu", "081234567890", 2), contact("Ayah", "081234567891", 1)))
        val o = Json.parseToJsonElement(BleJsonParser.buildConfigJson(c).getOrThrow()).jsonObject
        assertEquals(setOf("owner", "profile", "countdown", "contacts"), o.keys)
        val first = o.getValue("contacts").jsonArray.first().jsonObject
        assertEquals(setOf("n", "p", "pr"), first.keys)
        assertEquals("Ayah", first.getValue("n").jsonPrimitive.content)
    }

    @Test
    fun firmwareLimitsUseUtf8Bytes() {
        assertNotNull(BleJsonParser.validateText("Nama", "é".repeat(8)))
        assertNull(BleJsonParser.validateText("Nama", "é".repeat(7)))
        listOf("owner", "a/b", "a\\b", "a\"b", "a\nb", "Ayah}", "{Ibu").forEach {
            assertNotNull(BleJsonParser.validateText("Nama", it))
        }
        assertTrue(BleJsonParser.buildConfigJson(config().copy(owner = "x".repeat(20))).isFailure)
        assertTrue(BleJsonParser.buildConfigJson(config().copy(countdownSeconds = 4)).isFailure)
        assertTrue(BleJsonParser.buildConfigJson(config().copy(countdownSeconds = 121)).isFailure)
    }

    @Test
    fun contactValidationRejectsDuplicatesAndInvalidPriorities() {
        assertTrue(
            BleJsonParser.buildConfigJson(config(listOf(contact(), contact(priority = 2))))
                .isFailure
        )
        assertTrue(BleJsonParser.buildConfigJson(config(listOf(contact(priority = 3)))).isFailure)
        assertNotNull(BleJsonParser.validatePhone("1234567"))
        assertNotNull(BleJsonParser.validatePhone("+62 81234567"))
        assertNull(BleJsonParser.validatePhone("+628123456789"))
    }

    @Test
    fun emptyContactsAreIncludedToClearFirmwareStore() {
        val o =
            Json.parseToJsonElement(BleJsonParser.buildConfigJson(config(emptyList())).getOrThrow())
                .jsonObject
        assertEquals(JsonArray(emptyList()), o["contacts"])
    }

    @Test
    fun statusEventsAndReadbackFollowDifferentSchemas() {
        assertEquals(
            DeviceStatus.UNKNOWN,
            BleJsonParser.parseStatus("""{"st":"NEW_STATE"}""")?.status,
        )
        assertNull(BleJsonParser.parseStatus("broken"))
        assertNull(BleJsonParser.parseEvent("{}"))
        val e =
            BleJsonParser.parseEvent("""{"ph":"SENDING","seq":7,"ts":0,"lat":-7.8,"lon":110.3}""")!!
        assertEquals(110.3, e.longitude)
        assertEquals(7, e.seq)
        assertEquals(0L, e.timestampEpoch)
        assertEquals(EventPhase.UNKNOWN, BleJsonParser.parseEvent("""{"ph":"FUTURE"}""")?.phase)
        assertTrue(BleJsonParser.parseConfig(readback(config()))!!.matches(config()))
        assertNull(BleJsonParser.parseConfig("{}"))
    }

    @Test
    fun ussdUsesCommandBufferLimit() {
        assertNull(BleJsonParser.validateUssd("*888#"))
        assertNotNull(BleJsonParser.validateUssd("*".repeat(18)))
        assertNotNull(BleJsonParser.validateUssd("*123# CANCEL"))
        assertEquals("PULSA *888#", BleCommands.pulsa("*888#"))
    }

    @Test
    fun repositoryPersistsContactsAndKeepsPrioritiesContiguous() = runTest {
        val store = MemoryStore()
        val repo = ConfigRepository(store)
        assertNull(repo.addContact("Ayah", "081234567890"))
        assertNull(repo.addContact("Ibu", "081234567891"))
        assertNotNull(repo.addContact("Duplikat", "081234567890"))
        val ibu = repo.config.value.contacts.last()
        repo.setPrimary(ibu.id)
        assertEquals("Ibu", repo.config.value.contacts.first().name)
        repo.deleteContact(ibu.id)
        assertEquals(1, repo.config.value.contacts.single().priority)
        assertEquals(repo.config.value, ConfigRepository(store).config.value)
    }

    @Test
    fun syncRequiresFullReadbackNotOnlyContactCount() = runTest {
        val repo = ConfigRepository(MemoryStore())
        repo.replaceAll(config())
        repo.setLastDevice("device")
        val radio = FakeTransport()
        val ble = BleRepository(radio, repo)
        assertEquals(SyncResult.NotConfirmed, ble.syncConfig())
        assertTrue(repo.needsSync.first())
        radio.snapshot = readback(config().copy(owner = "Wrong"))
        assertEquals(SyncResult.ContentMismatch, ble.syncConfig())
        radio.snapshot = readback(config())
        assertEquals(SyncResult.Success, ble.syncConfig())
        assertFalse(repo.needsSync.first())
        repo.setLastDevice("other")
        assertTrue(repo.needsSync.first())
    }

    @Test
    fun clearingContactsIsAcknowledgedAndVerified() = runTest {
        val repo = ConfigRepository(MemoryStore())
        repo.replaceAll(config(emptyList()))
        repo.setLastDevice("device")
        val radio = FakeTransport()
        radio.snapshot = readback(config(emptyList()))
        assertEquals(SyncResult.Success, BleRepository(radio, repo).syncConfig())
        assertTrue(radio.commands.isEmpty())
        assertEquals(
            JsonArray(emptyList()),
            Json.parseToJsonElement(radio.configs.single()).jsonObject["contacts"],
        )
        radio.writeOk = false
        assertEquals(SyncResult.WriteFailed, BleRepository(radio, repo).syncConfig())
    }

    @Test
    fun disconnectedOperationsDoNotWrite() = runTest {
        val radio = FakeTransport()
        radio.disconnect()
        val repo = BleRepository(radio, ConfigRepository(MemoryStore()))
        assertEquals(SyncResult.NotConnected, repo.syncConfig())
        assertEquals(BalanceResult.NotConnected, repo.checkBalance("*888#"))
        assertTrue(radio.commands.isEmpty())
        assertTrue(radio.configs.isEmpty())
    }

    @Test
    fun cancellationWaitsForDeviceStateAndTimesOutWithoutConfirmation() = runTest {
        val radio = FakeTransport()
        radio.status.value = status(DeviceStatus.COUNTDOWN, 20)
        val repo = BleRepository(radio, ConfigRepository(MemoryStore()))
        assertFalse(repo.cancelAlarm())
        radio.onCommand = { radio.status.value = status(DeviceStatus.CANCELLED) }
        assertTrue(repo.cancelAlarm())
        assertEquals(listOf("CANCEL", "CANCEL"), radio.commands)
    }

    @Test
    fun oldBalanceIsNotReportedAsNewAndIncidentInterruptsPolling() = runTest {
        val radio = FakeTransport()
        radio.onRead = {
            readback(config(), "Rp 10000", 1 + (testScheduler.currentTime / 1000).toInt())
        }
        val repo =
            BleRepository(radio, ConfigRepository(MemoryStore())) { testScheduler.currentTime }
        assertEquals(BalanceResult.NoReply, repo.checkBalance("*888#"))
        radio.onCommand = { radio.status.value = status(DeviceStatus.VERIFY) }
        assertEquals(BalanceResult.Interrupted, repo.checkBalance("*888#"))
    }

    @Test
    fun balanceAcceptsFreshReadback() = runTest {
        val radio = FakeTransport()
        radio.snapshot = readback(config(), "Rp 10000", 100)
        radio.onCommand = { radio.snapshot = readback(config(), "Rp 9000", 0) }
        val repo =
            BleRepository(radio, ConfigRepository(MemoryStore())) { testScheduler.currentTime }
        assertEquals(BalanceResult.Success, repo.checkBalance("*888#"))
    }

    @Test
    fun wifiParsesStringNumbersAndIgnoresMalformedFrames() {
        val initial = SensorState()
        val next =
            reduceSensor(initial, "gyro_readings", """{"gyroX":"1.2","gyroY":"-2.3","gyroZ":"0"}""")
        assertTrue(next.connected)
        assertEquals(1.2, next.gyroX)
        assertEquals(next, reduceSensor(next, "gyro_readings", "bad"))
        assertEquals(next, reduceSensor(next, "temperature_reading", "NaN"))
        assertEquals(27.5, reduceSensor(next, "temperature_reading", "27.5").temperature)
    }

    @Test
    fun wifiAddressValidationAndPaths() {
        assertEquals("http://192.168.1.10", sensorBaseUrl("192.168.1.10"))
        assertEquals("http://drivesafe.local", sensorBaseUrl("http://drivesafe.local/"))
        listOf(
                "https://example.com",
                "http://user:pass@192.168.1.10",
                "http://192.168.1.10/reset",
                "file:///tmp/a",
            )
            .forEach { assertFails { sensorBaseUrl(it) } }
    }
}
