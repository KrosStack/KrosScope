package io.github.krosstack.kscope.cli.serve.probe

import io.github.krosstack.kscope.cli.serve.ServeClient
import io.github.krosstack.kscope.cli.serve.ServeMetadata
import io.github.krosstack.kscope.cli.serve.ServeRequest
import io.github.krosstack.kscope.cli.serve.ServeResponse
import io.github.krosstack.kscope.cli.serve.ServeWire
import io.github.krosstack.kscope.service.KrosScope
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals

class ServeIncompleteAnswerTest {
    @Test
    fun `a greeted stop that loses its exit is distinguished from an absent server`() {
        assertEquals(1, exchange("stop"))
    }

    @Test
    fun `a greeted command that loses its exit fails`() {
        assertEquals(1, exchange("command"))
    }

    @Test
    fun `a greeted reload that loses its exit stays unanswered`() {
        assertEquals(null, exchange("reload"))
    }

    private fun exchange(action: String): Int? =
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            val server = Thread {
                listener.accept().use { socket ->
                    socket.getInputStream().bufferedReader().readLine()
                    val writer = socket.getOutputStream().bufferedWriter(Charsets.UTF_8)
                    writer.write(ServeWire.encode(ServeResponse("hello")) + "\n")
                    writer.flush()
                }
            }.apply { start() }
            try {
                val metadata = ServeMetadata(
                    0,
                    listener.localPort,
                    "t",
                    KrosScope.toolVersion(),
                    ServeWire.PROTOCOL,
                    "then",
                )
                ServeClient.exchange(metadata, ServeRequest(token = "t", action = action)) {}
            } finally {
                listener.close()
                server.join()
            }
        }
}
