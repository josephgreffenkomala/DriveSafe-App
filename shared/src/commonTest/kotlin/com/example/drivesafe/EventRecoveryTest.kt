@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.drivesafe

import com.example.drivesafe.ble.EventRecovery
import com.example.drivesafe.model.AccidentEvent
import com.example.drivesafe.model.EventPhase
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*

class EventRecoveryTest {
    // Same field order/precision as DriveSafe-firmware 1.2.0 notifyEvent(). Exceeds a negotiated MTU of 185 - 3.
    private val firmwareEvent =
        """{"seq":1,"ph":"SENDING","ts":1789564985,"g":4.82,"j":3412.0,"r":1180.5,"roll":72.4,"pitch":11.2,"sev":1,"sevn":"Sedang","type":2,"typen":"Ditabrak belakang","lat":-7.765400,"lon":110.372100,"map":"maps.google.com/?q=-7.76540,110.37210"}"""

    @Test
    fun truncatedFirmwareNotificationRecoversFullAccidentValue() = runTest {
        assertTrue(firmwareEvent.encodeToByteArray().size > 182)
        val events = mutableListOf<AccidentEvent>()
        var reads = 0
        val reader =
            EventRecovery(
                backgroundScope,
                {
                    reads++
                    firmwareEvent
                },
                events::add,
            )
        reader.notification(firmwareEvent.take(182))
        runCurrent()
        assertEquals(1, reads)
        assertEquals(EventPhase.SENDING, events.single().phase)
        assertEquals(110.3721, events.single().longitude)
    }

    @Test
    fun completeNotificationAndClearedSentinelNeedNoRead() = runTest {
        val events = mutableListOf<AccidentEvent>()
        val reader = EventRecovery(backgroundScope, { error("Unexpected read") }, events::add)
        reader.notification(firmwareEvent)
        reader.notification("{}")
        runCurrent()
        assertEquals(1, events.size)
    }

    @Test
    fun notificationDuringRecoveryRequestsLatestPhaseWithoutConcurrentReads() = runTest {
        val events = mutableListOf<AccidentEvent>()
        val firstRead = CompletableDeferred<String?>()
        var reads = 0
        val reader =
            EventRecovery(
                backgroundScope,
                {
                    if (++reads == 1) firstRead.await()
                    else firmwareEvent.replace("SENDING", "SENT")
                },
                events::add,
            )
        reader.refresh()
        runCurrent()
        reader.notification(firmwareEvent.take(182))
        assertEquals(1, reads)
        firstRead.complete(firmwareEvent)
        runCurrent()
        assertEquals(2, reads)
        assertEquals(EventPhase.SENT, events.last().phase)
    }

    @Test
    fun disconnectDropsOldReadAndReconnectRecoversCurrentEvent() = runTest {
        val events = mutableListOf<AccidentEvent>()
        var old = true
        val reader =
            EventRecovery(
                backgroundScope,
                {
                    if (old)
                        withContext(NonCancellable) {
                            delay(100)
                            firmwareEvent
                        }
                    else firmwareEvent.replace("\"seq\":1", "\"seq\":2")
                },
                events::add,
            )
        reader.refresh()
        runCurrent()
        reader.reset()
        old = false
        reader.refresh()
        runCurrent()
        advanceTimeBy(101)
        runCurrent()
        assertEquals(listOf(2), events.map { it.seq })
    }
}
