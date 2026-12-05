package io.github.krosstack.kscope.cli.serve

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.service.KrosScope
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServeProtocolTest {
    @Test
    fun `bad tokens oversized lines and silent connections close without an answer`() = inScannedWorkspace { root ->
        val server = ServeServer.open(root, ServeSettings(requestTimeoutMillis = 1_500))
        val executor = Executors.newSingleThreadExecutor()
        val running = executor.submit { server.run() }
        try {
            val request = ServeRequest(token = "wrong", arguments = listOf("info"), directory = root.toString())
            assertClosed(server, ServeWire.encode(request))
            assertClosed(server, "{\"arguments\":[\"info\"],\"directory\":\"unused\"}")
            assertClosed(server, "x".repeat(ServeWire.MAX_REQUEST_BYTES + 1))
            server.connect().use { socket ->
                socket.soTimeout = 60_000
                assertEquals(-1, socket.getInputStream().read())
            }
            assertEquals(0, server.query(listOf("info")).exitCode)
        } finally {
            server.requestStop()
            running.get(60, TimeUnit.SECONDS)
            executor.shutdownNow()
            server.close()
        }
    }

    @Test
    fun `the server refuses structure and rejects unserved commands`() = inScannedWorkspace { root ->
        withTestServer(root) { server ->
            for (args in listOf(listOf("doctor"), listOf("info", "--structure"), listOf("serve"))) {
                val answer = server.query(args)
                assertEquals(2, answer.exitCode)
                if ("--structure" in args) {
                    assertTrue(answer.stderr.contains("not served"))
                    assertEquals(1, answer.stderr.trimEnd().lines().size)
                } else {
                    assertTrue(answer.stderr.contains(args.first()))
                }
            }
            assertEquals(0, server.query(listOf("info")).exitCode)
        }
    }

    @Test
    fun `an interrupted exchange ends although the server never sends the rest of its answer`() {
        stalledAfterHello { metadata, greeted ->
            val outcome = AtomicReference<Int?>()
            val finished = CountDownLatch(1)
            val client = Thread {
                outcome.set(ServeClient.exchange(metadata, ServeRequest(token = "t", action = "status")) {})
                finished.countDown()
            }.apply { start() }
            assertTrue(greeted.await(10, TimeUnit.SECONDS))

            client.interrupt()

            assertTrue(finished.await(10, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `a control answer that stops after the greeting is unanswered after the requested limit`() {
        stalledAfterHello { metadata, _ ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val request = ServeRequest(token = "t", action = "reload")
                val code = executor.submit<Int?> {
                    ServeClient.exchange(metadata, request, requireCompatible = false, answerTimeoutMillis = 300) {}
                }

                assertNull(code.get(10, TimeUnit.SECONDS))
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test
    fun `metadata of a process that started at another time is not a live server`() = inScannedWorkspace { root ->
        withTestServer(root) { server ->
            val reused = server.metadata.copy(processStart = "2000-01-01T00:00:00Z")

            assertTrue(ServeClient.alive(server.metadata))
            assertFalse(ServeClient.alive(reused))
        }
    }

    private fun stalledAfterHello(block: (ServeMetadata, CountDownLatch) -> Unit) {
        val listener = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val greeted = CountDownLatch(1)
        val accepted = CopyOnWriteArrayList<Socket>()
        val accepting = Thread {
            try {
                val client = listener.accept().also { accepted += it }
                client.getInputStream().bufferedReader().readLine()
                val writer = client.getOutputStream().bufferedWriter()
                writer.write(ServeWire.encode(ServeResponse("hello")) + "\n")
                writer.flush()
                greeted.countDown()
            } catch (_: IOException) {
                return@Thread
            }
        }.apply {
            isDaemon = true
            start()
        }
        try {
            val version = KrosScope.toolVersion()
            val metadata = ServeMetadata(0, listener.localPort, "t", version, ServeWire.PROTOCOL, "then")
            block(metadata, greeted)
        } finally {
            accepted.forEach(Socket::close)
            listener.close()
            accepting.join()
        }
    }

    private fun assertClosed(server: ServeServer, line: String) {
        server.connect().use { socket ->
            socket.soTimeout = 60_000
            runCatching { socket.getOutputStream().write((line + "\n").toByteArray(Charsets.UTF_8)) }
            assertEquals(-1, socket.getInputStream().read())
        }
    }
}

internal fun ServeServer.connect(): Socket = Socket(boundAddress, metadata.port)

internal fun ServeServer.query(arguments: List<String>): ServeAnswer {
    val stdout = StringBuilder()
    val stderr = StringBuilder()
    val request = ServeRequest(
        metadata.token,
        arguments + listOf("--workspace", workspace.toString()),
        Path.of("").toAbsolutePath().toString(),
    )
    val code = ServeClient.exchange(metadata, request) { chunk ->
        if (chunk.stream == "stdout") stdout.append(chunk.text) else stderr.append(chunk.text)
    }
    return ServeAnswer(stdout.toString(), stderr.toString(), checkNotNull(code))
}

internal data class ServeAnswer(val stdout: String, val stderr: String, val exitCode: Int)
