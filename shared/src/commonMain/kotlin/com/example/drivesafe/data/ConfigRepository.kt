package com.example.drivesafe.data

import com.example.drivesafe.ble.BleJsonParser
import com.example.drivesafe.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface PreferenceStore {
    fun get(key: String): String?

    /** Must persist before returning; implementations throw on failure. */
    fun put(key: String, value: String?)
}

class ConfigRepository(private val store: PreferenceStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val current =
        MutableStateFlow(
            runCatching { json.decodeFromString<DeviceConfig>(store.get("mobile_config") ?: "") }
                .getOrDefault(DeviceConfig.DEFAULT)
        )
    val config: StateFlow<DeviceConfig> = current.asStateFlow()
    private val synced = MutableStateFlow(store.get("synced_signature"))
    val needsSync: Flow<Boolean> = combine(current, synced) { c, s -> c.signature() != s }
    private val lastDevice = MutableStateFlow(store.get("last_device_address"))
    val lastDeviceAddress: StateFlow<String?> = lastDevice.asStateFlow()

    suspend fun currentConfig() = current.value

    private fun persist(c: DeviceConfig) {
        store.put("mobile_config", json.encodeToString(c))
        current.value = c
    }

    private fun renumber(contacts: List<EmergencyContact>) =
        contacts.mapIndexed { i, c -> c.copy(priority = i + 1) }

    suspend fun addContact(name: String, phone: String): String? =
        lock.withLock {
            val n = name.trim()
            val p = phone.trim()
            val list = current.value.contacts
            val error =
                BleJsonParser.validateContact(n, p)
                    ?: when {
                        list.size >= 5 -> "Maksimal 5 kontak"
                        list.any { it.phone == p } -> "Nomor ini sudah terdaftar"
                        else -> null
                    }
            if (error == null)
                persist(
                    current.value.copy(
                        contacts =
                            renumber(
                                list +
                                    EmergencyContact(name = n, phone = p, priority = list.size + 1)
                            )
                    )
                )
            error
        }

    suspend fun updateContact(id: String, name: String, phone: String): String? =
        lock.withLock {
            val n = name.trim()
            val p = phone.trim()
            val list = current.value.contacts
            val error =
                BleJsonParser.validateContact(n, p)
                    ?: when {
                        list.none { it.id == id } -> "Kontak tidak ditemukan"
                        list.any { it.id != id && it.phone == p } -> "Nomor ini sudah terdaftar"
                        else -> null
                    }
            if (error == null)
                persist(
                    current.value.copy(
                        contacts =
                            list.map { if (it.id == id) it.copy(name = n, phone = p) else it }
                    )
                )
            error
        }

    suspend fun deleteContact(id: String) =
        lock.withLock {
            persist(
                current.value.copy(
                    contacts = renumber(current.value.contacts.filterNot { it.id == id })
                )
            )
        }

    suspend fun setPrimary(id: String) =
        lock.withLock {
            val list = current.value.contacts
            val target = list.find { it.id == id } ?: return@withLock
            persist(
                current.value.copy(
                    contacts = renumber(listOf(target) + list.filterNot { it.id == id })
                )
            )
        }

    suspend fun saveSettings(owner: String, profile: String, countdownSeconds: Int): String? =
        lock.withLock {
            val candidate =
                current.value.copy(
                    owner = owner.trim(),
                    profile = profile,
                    countdownSeconds = countdownSeconds,
                )
            val error = BleJsonParser.buildConfigJson(candidate).exceptionOrNull()?.message
            if (error == null) persist(candidate)
            error
        }

    suspend fun savePairingDetails(name: String, profile: String) =
        lock.withLock {
            require(BleJsonParser.isValidProfile(profile))
            persist(current.value.copy(vehicleName = name.trim().take(80), profile = profile))
        }

    suspend fun replaceAll(config: DeviceConfig) =
        lock.withLock {
            val normalized =
                config.copy(contacts = renumber(config.contacts.sortedBy { it.priority }))
            require(BleJsonParser.buildConfigJson(normalized).isSuccess) {
                "Konfigurasi alat tidak valid"
            }
            persist(normalized)
            markSynced(normalized)
        }

    suspend fun markSynced(config: DeviceConfig) {
        store.put("synced_signature", config.signature())
        synced.value = config.signature()
    }

    /** A fresh device read supersedes an older persisted sync marker. */
    suspend fun reconcileDeviceConfig(snapshot: DeviceConfigSnapshot) =
        lock.withLock {
            val signature = current.value.takeIf { snapshot.matches(it) }?.signature()
            store.put("synced_signature", signature)
            synced.value = signature
        }

    suspend fun setLastDevice(address: String) {
        if (lastDevice.value != address) {
            store.put("synced_signature", null)
            synced.value = null
        }
        store.put("last_device_address", address)
        lastDevice.value = address
    }

    suspend fun clearLastDevice() {
        store.put("last_device_address", null)
        store.put("synced_signature", null)
        lastDevice.value = null
        synced.value = null
    }
}
