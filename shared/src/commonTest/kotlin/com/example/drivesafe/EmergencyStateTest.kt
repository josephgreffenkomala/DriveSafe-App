@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.drivesafe

import com.example.drivesafe.data.*
import com.example.drivesafe.model.*
import com.example.drivesafe.viewmodel.DeviceViewModel
import kotlin.test.*
import kotlinx.coroutines.test.*

class EmergencyStateTest {
    @Test
    fun countdownUsesDeviceSecondsAndLocksCancellationForThreeSeconds() = runTest {
        val radio = FakeTransport()
        val model =
            DeviceViewModel(BleRepository(radio, ConfigRepository(MemoryStore())), backgroundScope)
        runCurrent()
        radio.status.value = status(DeviceStatus.COUNTDOWN, 30)
        runCurrent()
        assertEquals(30, model.ui.value.countdown?.secondsLeft)
        assertFalse(model.ui.value.countdown!!.canCancel)
        radio.status.value = status(DeviceStatus.COUNTDOWN, 27)
        runCurrent()
        assertTrue(model.ui.value.countdown!!.canCancel)
        radio.disconnect()
        radio.status.value = null
        runCurrent()
        assertNotNull(model.ui.value.countdown)
        assertFalse(model.ui.value.countdown!!.canCancel)
        radio.status.value = status(DeviceStatus.MONITOR)
        runCurrent()
        assertNull(model.ui.value.countdown)
    }

    @Test
    fun greenConfirmationRequiresCancelledStatusNotNormalCooldown() = runTest {
        val radio = FakeTransport()
        radio.status.value = status(DeviceStatus.COUNTDOWN, 10)
        radio.onCommand = { radio.status.value = status(DeviceStatus.COOLDOWN) }
        val repo = BleRepository(radio, ConfigRepository(MemoryStore()))
        assertFalse(repo.cancelAlarm())
    }

    @Test
    fun physicalCancellationConfirmsAndANewIncidentClearsOldConfirmation() = runTest {
        val radio = FakeTransport()
        val model =
            DeviceViewModel(BleRepository(radio, ConfigRepository(MemoryStore())), backgroundScope)
        runCurrent()
        radio.status.value = status(DeviceStatus.COUNTDOWN, 15)
        runCurrent()
        radio.status.value = status(DeviceStatus.CANCELLED)
        runCurrent()
        assertTrue(model.ui.value.cancellationConfirmed)
        radio.status.value = status(DeviceStatus.COUNTDOWN, 30)
        runCurrent()
        assertFalse(model.ui.value.cancellationConfirmed)
    }
}
