package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupervisorShutdownTest {
    private val directory = Files.createTempDirectory("kscope-supervisor-shutdown-test")

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `JVM shutdown deletes supervisor files while the runner remains blocked`() {
        val java = Path.of(System.getProperty("java.home"), "bin", if (isWindows()) "java.exe" else "java")
        val process = ProcessBuilder(
            java.toString(),
            "-cp",
            System.getProperty("java.class.path"),
            SupervisorShutdownProbe::class.java.name,
            directory.toString(),
        ).redirectError(directory.resolve("probe.err").toFile()).start()
        var supervisorFiles: Path? = null
        try {
            process.inputStream.bufferedReader().use { reader ->
                assertEquals("READY", CompletableFuture.supplyAsync { reader.readLine() }.get(30, TimeUnit.SECONDS))
                supervisorFiles = Path.of(Files.readString(directory.resolve("supervisor-path")))
                process.outputStream.write(1)
                process.outputStream.flush()
                assertTrue(process.waitFor(30, TimeUnit.SECONDS))
            }
            assertEquals(0, process.exitValue())
            assertFalse(Files.exists(checkNotNull(supervisorFiles)))
        } finally {
            process.destroyForcibly()
            assertTrue(process.waitFor(30, TimeUnit.SECONDS))
            process.outputStream.close()
            process.errorStream.close()
            supervisorFiles?.let(TemporaryTree::deleteEventually)
        }
    }
}
