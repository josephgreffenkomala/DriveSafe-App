package com.example.drivesafe

import com.example.drivesafe.sensor.SensorClient
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class SensorIntegrationTest {
    @Test
    fun consumesFirmwareSseAndCallsAllResetRoutes() = runBlocking {
        val requested = ConcurrentLinkedQueue<String>()
        val executor = Executors.newCachedThreadPool()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = executor
        server.createContext("/events") { exchange ->
            requested.add(exchange.requestURI.path)
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            try {
                exchange.responseBody.use { output ->
                    repeat(100) {
                        output.write(
                            ("event: gyro_readings\ndata: {\"gyroX\":\"1.2\",\"gyroY\":\"2.3\",\"gyroZ\":\"3.4\"}\n\n" +
                                    "event: accelerometer_readings\ndata: {\"accX\":\"1.0\",\"accY\":\"2.0\",\"accZ\":\"9.8\"}\n\n" +
                                    "event: temperature_reading\ndata: 27.5\n\n")
                                .toByteArray()
                        )
                        output.flush()
                        Thread.sleep(60)
                    }
                }
            } catch (_: java.io.IOException) {} catch (_: InterruptedException) {} finally {
                exchange.close()
            }
        }
        for (path in listOf("/reset", "/resetX", "/resetY", "/resetZ")) server.createContext(
            path
        ) { exchange ->
            requested.add(exchange.requestURI.path)
            val bytes = "OK".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = HttpClient(CIO) { install(SSE) }
        val sensor = SensorClient(scope, client)
        try {
            sensor.connect("http://127.0.0.1:${server.address.port}")
            val state =
                withTimeout(5000) {
                    sensor.state.first {
                        it.connected && it.hasAcceleration && it.temperature != null
                    }
                }
            assertEquals(1.2, state.gyroX)
            assertEquals(9.8, state.accZ)
            assertEquals(27.5, state.temperature)
            for (axis in listOf("", "X", "Y", "Z")) assertTrue(sensor.reset(axis))
            assertEquals(
                listOf("/events", "/reset", "/resetX", "/resetY", "/resetZ"),
                requested.toList(),
            )
            sensor.disconnect()
            assertFalse(sensor.state.value.connected)
        } finally {
            sensor.close()
            scope.cancel()
            server.stop(0)
            executor.shutdownNow()
        }
    }
}
