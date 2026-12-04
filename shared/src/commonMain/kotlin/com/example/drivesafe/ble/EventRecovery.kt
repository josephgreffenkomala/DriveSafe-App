package com.example.drivesafe.ble

import com.example.drivesafe.model.AccidentEvent
import kotlinx.coroutines.*

/** EVENT exceeds a notification's MTU on firmware 1.2.0; read its full value as fallback. */
class EventRecovery(
    private val scope: CoroutineScope,
    private val read: suspend () -> String?,
    private val publish: (AccidentEvent) -> Unit,
) {
    private var job: Job? = null
    private var requested = false
    private var generation = 0L

    fun notification(json: String) {
        val event = BleJsonParser.parseEvent(json)
        if (event != null) publish(event) else if (json.trim() != "{}") refresh()
    }

    /** Also recover an event already in progress when connecting or reconnecting. */
    fun refresh() {
        requested = true
        if (job?.isActive == true) return
        val session = generation
        job =
            scope.launch {
                do {
                    requested = false
                    val json = read()
                    ensureActive()
                    if (generation != session) return@launch
                    json?.let { BleJsonParser.parseEvent(it) }?.let(publish)
                } while (requested)
            }
    }

    fun reset() {
        generation++
        requested = false
        job?.cancel()
        job = null
    }
}
