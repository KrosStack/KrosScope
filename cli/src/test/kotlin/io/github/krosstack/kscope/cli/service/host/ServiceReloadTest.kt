package io.github.krosstack.kscope.cli.service.host

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.serve.ServeAnswer
import io.github.krosstack.kscope.cli.serve.ServeMetadata
import io.github.krosstack.kscope.cli.serve.ServeServer
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.service.home.ServiceFile
import io.github.krosstack.kscope.cli.service.home.WorkspacePaths
import io.github.krosstack.kscope.cli.service.inServiceHome
import io.github.krosstack.kscope.cli.service.inTwoScannedWorkspaces
import io.github.krosstack.kscope.cli.service.runService
import io.github.krosstack.kscope.cli.service.stdoutLines
import io.github.krosstack.kscope.cli.service.workspaceLines
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ServiceReloadTest {
    @Test
    fun `reload after remove closes that workspace and leaves the other server as it was`() =
        inTwoScannedWorkspaces { removed, kept ->
            inServiceHome { home ->
                withTestService(home, listOf(removed, kept)) { service ->
                    service.awaitServed(removed)
                    val survivor = service.awaitServed(kept)
                    val before = assertNotNull(ServeMetadata.read(kept))

                    val result = runService(home, "remove", "--workspace", removed.toString())

                    assertEquals(0, result.statusCode, result.output)
                    assertFalse(Files.exists(ServeMetadata.file(removed)))
                    assertEquals(before, ServeMetadata.read(kept))
                    assertEquals(0, runKscope("info", "--workspace", kept.toString()).statusCode)
                    assertEquals(1, survivor.requestCount)
                    val lines = runService(home, "status").workspaceLines()
                    assertEquals(listOf(kept.toRealPath().toString()), lines.map { it.substringBefore(": ") })
                }
            }
        }

    @Test
    fun `add while the service runs takes the new workspace up`() = inWorkspace { first ->
        inWorkspace { second ->
            inServiceHome { home ->
                withTestService(home, listOf(first)) { service ->
                    service.awaitServed(first)

                    val result = runService(home, "add", "--workspace", second.toString())

                    assertEquals(listOf("Added ${second.toRealPath()}."), result.stdoutLines())
                    service.awaitServed(second)
                    assertTrue(Files.exists(ServeMetadata.file(second)))
                    assertTrue(Files.exists(ServeMetadata.file(first)))
                }
            }
        }
    }

    @Test
    fun `a file that cannot be read keeps the current workspaces and is reported`() = inScannedWorkspace { root ->
        inServiceHome { home ->
            withTestService(home, listOf(root)) { service ->
                val server = service.awaitServed(root)
                Files.writeString(home.resolve("service.toml"), "workspaces = 3\n")

                val answer = service.control("reload")

                assertEquals(1, answer.exitCode)
                assertTrue(answer.stderr.contains("service.toml"), answer.stderr)
                assertEquals(server.metadata, ServeMetadata.read(root))
                assertEquals(0, runKscope("info", "--workspace", root.toString()).statusCode)
            }
        }
    }

    @Test
    fun `reloads that overlap apply the latest state of the file last`() = inWorkspace { first ->
        inWorkspace { second ->
            inWorkspace { third ->
                inServiceHome { home ->
                    val release = CountDownLatch(1)
                    val serving = { server: ServeServer ->
                        server.run()
                        if (server.workspace == WorkspacePaths.real(first)) release.await()
                    }
                    val settings = ServiceSettings(ServeSettings(watch = quietWatch()), serving = serving)
                    withTestService(home, listOf(first), settings) { service ->
                        service.awaitServed(first)
                        val file = ServiceFile(home.resolve("service.toml"))
                        val executor = Executors.newFixedThreadPool(2)
                        try {
                            file.write(emptyList())
                            val removing = executor.submit<ServeAnswer> { service.control("reload") }
                            awaitControlThreadsInStates(Thread.State.WAITING)
                            file.write(listOf(WorkspacePaths.key(WorkspacePaths.real(second))))
                            val adding = executor.submit<ServeAnswer> { service.control("reload") }
                            awaitControlThreadsInStates(Thread.State.BLOCKED)
                            file.write(listOf(WorkspacePaths.key(WorkspacePaths.real(third))))

                            release.countDown()

                            assertEquals(0, removing.get(60, TimeUnit.SECONDS).exitCode)
                            assertEquals(0, adding.get(60, TimeUnit.SECONDS).exitCode)
                            val kept = service.control("status").stdout
                            assertTrue(kept.contains(WorkspacePaths.real(third).toString()), kept)
                            assertFalse(kept.contains(WorkspacePaths.real(second).toString()), kept)
                        } finally {
                            release.countDown()
                            executor.shutdownNow()
                        }
                    }
                }
            }
        }
    }

    private fun awaitControlThreadsInStates(state: Thread.State) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(CONTROL_SECONDS)
        while (System.nanoTime() < deadline) {
            val threads = Thread.getAllStackTraces().keys
            if (threads.any { it.name == "kscope-service-control" && it.state == state }) return
            Thread.yield()
        }
        error("No control thread reached $state")
    }

    private companion object {
        const val CONTROL_SECONDS = 30L
    }
}
