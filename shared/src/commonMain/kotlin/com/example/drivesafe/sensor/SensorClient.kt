package com.example.drivesafe.sensor

import com.example.drivesafe.data.PreferenceStore
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.sse.*
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlin.time.TimeSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** Preview-only Wi-Fi telemetry from src/main.cpp. It cannot send SMS or cancel BLE alarms. */
data class SensorState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val error: String? = null,
    val gyroX: Double = 0.0,
    val gyroY: Double = 0.0,
    val gyroZ: Double = 0.0,
    val accX: Double = 0.0,
    val accY: Double = 0.0,
    val accZ: Double = 0.0,
    val temperature: Double? = null,
    val hasGyro: Boolean = false,
    val hasAcceleration: Boolean = false,
)

fun reduceSensor(state: SensorState, event: String?, data: String): SensorState =
    runCatching {
            fun number(o: JsonObject, key: String) =
                o[key]?.jsonPrimitive?.content?.toDoubleOrNull()?.takeIf { it.isFinite() }
                    ?: error("Invalid sensor value")
            when (event) {
                "gyro_readings" ->
                    Json.parseToJsonElement(data).jsonObject.let {
                        state.copy(
                            connected = true,
                            connecting = false,
                            error = null,
                            gyroX = number(it, "gyroX"),
                            gyroY = number(it, "gyroY"),
                            gyroZ = number(it, "gyroZ"),
                            hasGyro = true,
                        )
                    }
                "accelerometer_readings" ->
                    Json.parseToJsonElement(data).jsonObject.let {
                        state.copy(
                            connected = true,
                            connecting = false,
                            error = null,
                            accX = number(it, "accX"),
                            accY = number(it, "accY"),
                            accZ = number(it, "accZ"),
                            hasAcceleration = true,
                        )
                    }
                "temperature_reading" ->
                    state.copy(
                        connected = true,
                        connecting = false,
                        error = null,
                        temperature = data.toDouble().also { require(it.isFinite()) },
                    )
                else -> state
            }
        }
        .getOrDefault(state)

/**
 * Accept only a LAN host; prevent credentials, paths, query strings, and accidental remote calls.
 */
fun sensorBaseUrl(input: String): String {
    val raw = input.trim().removeSuffix("/")
    val url = Url(if ("://" in raw) raw else "http://$raw")
    require(url.protocol == URLProtocol.HTTP || url.protocol == URLProtocol.HTTPS) {
        "Gunakan alamat HTTP atau HTTPS alat"
    }
    require(
        url.user.isNullOrEmpty() &&
            url.password.isNullOrEmpty() &&
            url.encodedPath in listOf("", "/") &&
            url.parameters.isEmpty() &&
            url.fragment.isEmpty()
    ) {
        "Masukkan alamat IP atau hostname alat tanpa path"
    }
    val h = url.host.lowercase()
    require(h.endsWith(".local") || h == "localhost" || h == "127.0.0.1" || isPrivateIpv4(h)) {
        "Gunakan alamat jaringan lokal ESP32"
    }
    return url.toString().removeSuffix("/")
}

private fun isPrivateIpv4(host: String): Boolean {
    val octets = host.split('.').map { it.toIntOrNull() ?: return false }
    if (octets.size != 4 || octets.any { it !in 0..255 }) return false
    return octets[0] == 10 ||
        (octets[0] == 192 && octets[1] == 168) ||
        (octets[0] == 172 && octets[1] in 16..31)
}

class SensorClient(
    private val scope: CoroutineScope,
    private val client: HttpClient = HttpClient {
        install(SSE)
        install(HttpTimeout) {
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 6000
        }
    },
    private val store: PreferenceStore? = null,
    private val staleAfterMillis: Long = 6500,
    private val firstDataTimeoutMillis: Long = 10000,
) {
    init {
        require(staleAfterMillis > 0 && firstDataTimeoutMillis > 0)
    }

    private val mutable = MutableStateFlow(SensorState())
    val state = mutable.asStateFlow()
    private val savedAddress = MutableStateFlow(store?.get("sensor_address").orEmpty())
    val lastAddress = savedAddress.asStateFlow()
    private var stream: Job? = null
    private var base: String? = null
    private var generation = 0L

    fun connect(address: String) {
        val target =
            runCatching { sensorBaseUrl(address) }
                .getOrElse {
                    disconnect()
                    mutable.value = SensorState(error = it.message)
                    return
                }
        disconnect()
        try {
            store?.put("sensor_address", target)
        } catch (e: Exception) {
            mutable.value = SensorState(error = "Alamat alat tidak dapat disimpan. Coba lagi.")
            return
        }
        savedAddress.value = target
        base = target
        val session = generation
        mutable.value = SensorState(connecting = true)
        stream =
            scope.launch session@{
                var received = false
                var lastFrame = TimeSource.Monotonic.markNow()
                val watchdog = launch {
                    while (isActive) {
                        delay(minOf(250L, staleAfterMillis))
                        val timeout = if (received) staleAfterMillis else firstDataTimeoutMillis
                        if (lastFrame.elapsedNow().inWholeMilliseconds >= timeout) {
                            failSession(
                                session,
                                if (received)
                                    "Data sensor terhenti. Periksa Wi-Fi lalu hubungkan kembali."
                                else
                                    "Alat belum mengirim data sensor. Periksa alamat dan firmware ESP32.",
                            )
                            this@session.cancel("Sensor data timed out")
                        }
                    }
                }
                try {
                    client.sse("$target/events") {
                        var lastPublished = TimeSource.Monotonic.markNow()
                        var pending = SensorState(connecting = true)
                        incoming.collect { event ->
                            if (session != generation) return@collect
                            val next = reduceSensor(pending, event.event, event.data ?: "")
                            // Even identical valid readings prove that the device is still live.
                            if (next !== pending) {
                                received = true
                                lastFrame = TimeSource.Monotonic.markNow()
                            }
                            pending = next
                            if (
                                pending.connected &&
                                    (!mutable.value.connected ||
                                        lastPublished.elapsedNow().inWholeMilliseconds >= 50)
                            ) {
                                mutable.value = pending
                                lastPublished = TimeSource.Monotonic.markNow()
                            }
                        }
                    }
                    failSession(session, "Koneksi terputus. Hubungkan kembali.")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failSession(
                        session,
                        "Tidak bisa membaca sensor. Periksa Wi-Fi dan alamat alat.",
                    )
                } finally {
                    watchdog.cancel()
                }
            }
    }

    private fun failSession(session: Long, message: String) {
        if (session == generation) {
            base = null
            mutable.value = SensorState(error = message)
        }
    }

    fun disconnect() {
        generation++
        stream?.cancel()
        stream = null
        base = null
        mutable.value = SensorState()
    }

    suspend fun reset(axis: String = ""): Boolean {
        require(axis in listOf("", "X", "Y", "Z"))
        if (!mutable.value.connected) return false
        val target = base ?: return false
        val session = generation
        return try {
            val accepted =
                withTimeout(5000) {
                    val response = client.get("$target/reset$axis")
                    response.status.isSuccess() && response.bodyAsText().trim() == "OK"
                }
            accepted && session == generation && mutable.value.connected
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) false else throw e
        } catch (e: Exception) {
            false
        }
    }

    fun close() {
        disconnect()
        client.close()
    }
}
