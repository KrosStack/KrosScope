package io.github.krosstack.kscope.cli.service

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.serve.ServeMetadata
import io.github.krosstack.kscope.cli.serve.ServeResponse
import io.github.krosstack.kscope.cli.serve.ServeWire
import io.github.krosstack.kscope.cli.service.home.ServiceDirectory
import io.github.krosstack.kscope.cli.service.home.ServiceFile
import io.github.krosstack.kscope.cli.service.home.ServiceFileReading
import io.github.krosstack.kscope.cli.service.home.WorkspacePaths
import io.github.krosstack.kscope.service.KrosScope
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals

class ServiceUnansweredTest {
    private val unanswered = "The service did not answer; see `kscope service status`."

    private fun <T> withSilentService(home: Path, block: () -> T): T = SilentService().use { silent ->
        silent.announceIn(ServiceDirectory(home))
        block()
    }

    private fun kept(home: Path): List<String> =
        (ServiceFile(home.resolve("service.toml")).read() as ServiceFileReading.Read).workspaces

    @Test
    fun `add writes the file and then says that a running service did not answer`() = inWorkspace { root ->
        inServiceHome { home ->
            withSilentService(home) {
                val result = runService(home, "add", "--workspace", root.toString())

                assertEquals(1, result.statusCode, result.output)
                assertEquals(listOf("Added ${WorkspacePaths.real(root)}."), result.stdoutLines())
                assertEquals(unanswered, result.stderr.trimEnd())
                assertEquals(listOf(WorkspacePaths.key(WorkspacePaths.real(root))), kept(home))
            }
        }
    }

    @Test
    fun `remove writes the file and then says that a running service did not answer`() = inWorkspace { root ->
        inServiceHome { home ->
            ServiceFile(home.resolve("service.toml")).write(listOf(WorkspacePaths.key(WorkspacePaths.real(root))))
            withSilentService(home) {
                val result = runService(home, "remove", "--workspace", root.toString())

                assertEquals(1, result.statusCode, result.output)
                assertEquals(listOf("Removed ${WorkspacePaths.real(root)}."), result.stdoutLines())
                assertEquals(unanswered, result.stderr.trimEnd())
                assertEquals(emptyList(), kept(home))
            }
        }
    }

    @Test
    fun `stop does not say that a service which is alive does not run`() = inServiceHome { home ->
        withSilentService(home) {
            val result = runService(home, "stop")

            assertEquals(1, result.statusCode, result.output)
            assertEquals("", result.stdout)
            assertEquals(unanswered, result.stderr.trimEnd())
        }
    }

    @Test
    fun `stop does not report a stop that the service answered with a failure`() = inServiceHome { home ->
        FakeService().use { refusing ->
            refusing.announceIn(ServiceDirectory(home))

            val result = runService(home, "stop")

            assertEquals(1, result.statusCode, result.output)
            assertEquals("", result.stdout)
        }
    }

    @Test
    fun `remove writes the file and says that a service which stops after its greeting did not answer`() =
        inWorkspace { root ->
            inServiceHome { home ->
                ServiceFile(home.resolve("service.toml")).write(listOf(WorkspacePaths.key(WorkspacePaths.real(root))))
                FakeService(reply = Reply.WAIT).use { stalled ->
                    stalled.announceIn(ServiceDirectory(home))

                    val result = runService(home, "remove", "--workspace", root.toString())

                    assertEquals(1, result.statusCode, result.output)
                    assertEquals(unanswered, result.stderr.trimEnd())
                    assertEquals(emptyList(), kept(home))
                }
            }
        }

    @Test
    fun `remove reports an unanswered reload when the service closes after hello`() {
        inWorkspace { root ->
            inServiceHome { home ->
                ServiceFile(home.resolve("service.toml")).write(listOf(WorkspacePaths.key(WorkspacePaths.real(root))))
                FakeService(reply = Reply.CLOSED).use { service ->
                    service.announceIn(ServiceDirectory(home))

                    val result = runService(home, "remove", "--workspace", root.toString())

                    assertEquals(1, result.statusCode, result.output)
                    assertEquals(listOf("Removed ${WorkspacePaths.real(root)}."), result.stdoutLines())
                    assertEquals(unanswered, result.stderr.trimEnd())
                    assertEquals(emptyList(), kept(home))
                }
            }
        }
    }

    private enum class Reply { REFUSAL, WAIT, CLOSED }

    private class FakeService(private val reply: Reply = Reply.REFUSAL) : AutoCloseable {
        private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        private val held = CountDownLatch(1)
        private val accepting = Thread {
            try {
                while (true) {
                    socket.accept().use { client ->
                        client.getInputStream().bufferedReader().readLine() ?: return@use
                        val writer = client.getOutputStream().bufferedWriter()
                        writer.write(ServeWire.encode(ServeResponse("hello")) + "\n")
                        if (reply == Reply.REFUSAL) {
                            writer.write(ServeWire.encode(ServeResponse("exit", exitCode = 1)) + "\n")
                        }
                        writer.flush()
                        if (reply == Reply.WAIT) held.await()
                    }
                }
            } catch (_: IOException) {
                return@Thread
            }
        }.apply {
            isDaemon = true
            start()
        }

        fun announceIn(directory: ServiceDirectory) {
            ServeMetadata(
                ProcessHandle.current().pid(),
                socket.localPort,
                "token",
                KrosScope.toolVersion(),
                ServeWire.PROTOCOL,
                "then",
            ).writeTo(directory.metadataFile)
        }

        override fun close() {
            held.countDown()
            socket.close()
            accepting.join()
        }
    }
}
