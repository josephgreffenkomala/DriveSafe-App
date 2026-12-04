package com.example.drivesafe

import com.example.drivesafe.sensor.SensorClient
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

private class SensorFixture(
    private val mode: String = "normal",
    private val temperature: Double = 27.5,
    private val resetReply: String = "OK",
) : AutoCloseable {
    private val running = AtomicBoolean(true)
    private val executor = Executors.newCachedThreadPool()
    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            this.executor = this@SensorFixture.executor
            createContext("/events") { exchange ->
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, 0)
                try {
                    exchange.responseBody.use { output ->
                        var first = true
                        while (running.get()) {
                            val frame =
                                when {
                                    mode == "unknown" -> "event: unsupported\ndata: {}\n\n"
                                    mode == "stalled" && !first -> ": still open\n\n"
                                    else -> "event: temperature_reading\ndata: $temperature\n\n"
                                }
                            output.write(frame.toByteArray())
                            output.flush()
                            first = false
                            Thread.sleep(40)
                        }
                    }
                } catch (_: java.io.IOException) {} catch (_: InterruptedException) {} finally {
                    exchange.close()
                }
            }
            createContext("/reset") { exchange ->
                val bytes = resetReply.toByteArray()
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }
    val address
        get() = "http://127.0.0.1:${server.address.port}"

    override fun close() {
        running.set(false)
        server.stop(0)
        executor.shutdownNow()
    }
}

class SensorLifecycleTest {
    @Test
    fun stalledOpenStreamClearsLiveValuesAndPreventsResets() = runBlocking {
        SensorFixture("stalled").use { server ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val client =
                SensorClient(scope, HttpClient(CIO) { install(SSE) }, staleAfterMillis = 200)
            try {
                client.connect(server.address)
                withTimeout(5000) { client.state.first { it.connected } }
                val offline = withTimeout(5000) { client.state.first { it.error != null } }
                assertFalse(offline.connected)
                assertNull(offline.temperature)
                assertFalse(client.reset())
            } finally {
                client.close()
                scope.cancel()
            }
        }
    }

    @Test
    fun unknownEventsDoNotMasqueradeAsWorkingSensors() = runBlocking {
        SensorFixture("unknown").use { server ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val client =
                SensorClient(scope, HttpClient(CIO) { install(SSE) }, firstDataTimeoutMillis = 600)
            try {
                client.connect(server.address)
                val offline = withTimeout(5000) { client.state.first { it.error != null } }
                assertFalse(offline.connected)
                assertFalse(offline.connecting)
            } finally {
                client.close()
                scope.cancel()
            }
        }
    }

    @Test
    fun addressSurvivesRestartAndSwitchingServersCannotShowOldData() = runBlocking {
        SensorFixture(temperature = 27.5).use { first ->
            SensorFixture(temperature = 31.0).use { second ->
                val store = MemoryStore()
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val client = SensorClient(scope, HttpClient(CIO) { install(SSE) }, store)
                try {
                    client.connect(first.address)
                    withTimeout(5000) { client.state.first { it.temperature == 27.5 } }
                    client.connect(second.address)
                    withTimeout(5000) { client.state.first { it.temperature == 31.0 } }
                    delay(150)
                    assertEquals(31.0, client.state.value.temperature)
                    val restored = SensorClient(scope, HttpClient(CIO) { install(SSE) }, store)
                    try {
                        assertEquals(second.address, restored.lastAddress.value)
                    } finally {
                        restored.close()
                    }
                } finally {
                    client.close()
                    scope.cancel()
                }
            }
        }
    }

    @Test
    fun resetRequiresTheFirmwareAcknowledgementBody() = runBlocking {
        SensorFixture(resetReply = "NOT_OK").use { server ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val client = SensorClient(scope, HttpClient(CIO) { install(SSE) })
            try {
                client.connect(server.address)
                withTimeout(5000) { client.state.first { it.connected } }
                assertFalse(client.reset())
            } finally {
                client.close()
                scope.cancel()
            }
        }
    }
}
