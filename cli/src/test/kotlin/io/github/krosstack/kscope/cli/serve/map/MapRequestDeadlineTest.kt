package io.github.krosstack.kscope.cli.serve.map

import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class MapRequestDeadlineTest {
    @Test
    fun `header bytes arriving within the inactivity timeout cannot keep a handler forever`() {
        val host = MapHost(Path.of("workspace"), null) { 0L }
        MapServer.open("secret", host).use { server ->
            server.start()
            val address = MapAddress(server.url)
            Socket("127.0.0.1", address.port).use { client ->
                client.soTimeout = 10_000
                assertClosedWhileSending(client)
            }
        }
    }

    private fun assertClosedWhileSending(client: Socket) {
        val sender = Executors.newSingleThreadScheduledExecutor()
        try {
            val output = client.getOutputStream()
            output.write("GET /".toByteArray())
            output.flush()
            val sending = sender.scheduleAtFixedRate(
                {
                    output.write('a'.code)
                    output.flush()
                },
                0,
                250,
                TimeUnit.MILLISECONDS,
            )
            val received = readUntilClosed(client)
            sending.cancel(true)

            assertEquals(-1, received, "The unfinished request stayed open while bytes kept arriving")
        } finally {
            sender.shutdownNow()
            sender.awaitTermination(1, TimeUnit.SECONDS)
        }
    }

    private fun readUntilClosed(client: Socket): Int = try {
        client.getInputStream().read()
    } catch (_: SocketTimeoutException) {
        0
    } catch (_: SocketException) {
        -1
    }
}
