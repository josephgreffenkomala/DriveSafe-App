@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.drivesafe

import com.example.drivesafe.data.*
import com.example.drivesafe.model.*
import com.example.drivesafe.viewmodel.DeviceViewModel
import kotlin.test.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.*

class SyncIntegrationTest {
    @Test
    fun editedSettingsArePersistedBeforeSendingAndReadBackExactly() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        val saved = preferences.config.value
        val radio = FakeTransport()
        radio.onRead = { readback(preferences.config.value) }
        val repository = BleRepository(radio, preferences)
        assertEquals(SyncResult.Success, repository.saveSettingsAndSync("Lisa", "mobil", 45))
        val sent = Json.parseToJsonElement(radio.configs.single()).jsonObject
        assertEquals("Lisa", sent["owner"]!!.jsonPrimitive.content)
        assertEquals("mobil", sent["profile"]!!.jsonPrimitive.content)
        assertEquals(45, sent["countdown"]!!.jsonPrimitive.int)
        assertEquals(saved.contacts, preferences.config.value.contacts)
        assertFalse(preferences.needsSync.first())
    }

    @Test
    fun invalidEditsNeverWriteOrOverwriteTheSavedDraft() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        val saved = preferences.config.value
        val radio = FakeTransport()
        val repository = BleRepository(radio, preferences)
        assertIs<SyncResult.Invalid>(repository.saveSettingsAndSync("", "mobil", 45))
        assertEquals(saved, preferences.config.value)
        assertTrue(radio.configs.isEmpty())
    }

    @Test
    fun freshDeviceDifferencesInvalidatePersistedSyncStatus() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        assertFalse(preferences.needsSync.first())
        val radio = FakeTransport()
        val repository = BleRepository(radio, preferences)
        radio.snapshot = readback(config().copy(owner = "Changed"))
        repository.refreshDeviceConfig()
        assertTrue(preferences.needsSync.first())
        radio.snapshot = readback(config())
        repository.refreshDeviceConfig()
        assertFalse(preferences.needsSync.first())
    }

    @Test
    fun readBackRetriesTransientUnreadableConfig() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        val radio = FakeTransport()
        var reads = 0
        radio.onRead = { if (reads++ == 0) null else readback(config()) }
        assertEquals(SyncResult.Success, BleRepository(radio, preferences).syncConfig())
        assertEquals(2, reads)
    }

    @Test
    fun disconnectDuringReadCannotPublishAnOldSnapshot() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        val radio = FakeTransport()
        radio.onRead = {
            radio.disconnect()
            readback(config().copy(owner = "Wrong"))
        }
        assertNull(BleRepository(radio, preferences).refreshDeviceConfig())
        assertFalse(preferences.needsSync.first())
    }

    @Test
    fun balanceCheckStopsWhenBluetoothDisconnects() = runTest {
        val radio = FakeTransport()
        radio.onCommand = { radio.disconnect() }
        val repository =
            BleRepository(radio, ConfigRepository(MemoryStore())) { testScheduler.currentTime }
        assertEquals(BalanceResult.NotConnected, repository.checkBalance("*888#"))
        assertEquals(3000L, testScheduler.currentTime)
    }

    @Test
    fun screenActionReportsSuccessOnlyAfterDeviceConfirmation() = runTest {
        val preferences = ConfigRepository(MemoryStore())
        preferences.replaceAll(config())
        val radio = FakeTransport()
        radio.onRead = { readback(preferences.config.value) }
        val model = DeviceViewModel(BleRepository(radio, preferences), backgroundScope)
        runCurrent()
        var callbackInvoked = false
        var error: String? = "not completed"
        model.saveSettingsAndSync("Lisa", "sepeda", 15) {
            callbackInvoked = true
            error = it
        }
        runCurrent()
        assertTrue(callbackInvoked)
        assertNull(error)
        assertFalse(model.ui.value.isSyncing)
        assertEquals(
            "Lisa",
            Json.parseToJsonElement(radio.configs.single())
                .jsonObject["owner"]!!
                .jsonPrimitive
                .content,
        )
    }
}
