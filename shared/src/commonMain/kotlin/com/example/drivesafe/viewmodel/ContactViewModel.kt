package com.example.drivesafe.viewmodel

import com.example.drivesafe.model.DeviceConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * CRUD kontak + pengaturan. Mengirim ke alat dilakukan lewat DeviceViewModel.syncNow(). Fungsi yang
 * bisa gagal validasi memanggil onResult(pesanError) atau onResult(null) kalau sukses.
 */
class ContactViewModel(
    private val configRepo: com.example.drivesafe.data.ConfigRepository,
    private val viewModelScope: kotlinx.coroutines.CoroutineScope,
) {

    private val notice = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = notice.asSharedFlow()

    private fun launchAction(block: suspend () -> Unit) =
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                notice.emit(e.message ?: "Gagal menyimpan perubahan")
            }
        }

    val config: StateFlow<DeviceConfig> =
        configRepo.config.stateIn(viewModelScope, SharingStarted.Eagerly, DeviceConfig.DEFAULT)

    val needsSync: StateFlow<Boolean> =
        configRepo.needsSync.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun savePairingDetails(name: String, profile: String) {
        launchAction { configRepo.savePairingDetails(name, profile) }
    }

    fun addContact(name: String, phone: String, onResult: (String?) -> Unit = {}) {
        launchAction { onResult(configRepo.addContact(name, phone)) }
    }

    fun updateContact(id: String, name: String, phone: String, onResult: (String?) -> Unit = {}) {
        launchAction { onResult(configRepo.updateContact(id, name, phone)) }
    }

    fun deleteContact(id: String) {
        launchAction { configRepo.deleteContact(id) }
    }

    fun setPrimary(id: String) {
        launchAction { configRepo.setPrimary(id) }
    }

    fun saveSettings(
        owner: String,
        profile: String,
        countdownSeconds: Int,
        onResult: (String?) -> Unit = {},
    ) {
        launchAction { onResult(configRepo.saveSettings(owner, profile, countdownSeconds)) }
    }
}
