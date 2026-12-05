package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProcessCaptureTest {
    private val directory = Files.createTempDirectory("kscope-capture-test")
    private val javaName = if (isWindows()) "java.exe" else "java"
    private val java = Path.of(System.getProperty("java.home"), "bin", javaName).toString()

    @AfterTest
    fun cleanUp() {
        Thread.interrupted()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `capture retains NUL bytes and original line endings`() {
        val stub = directory.resolve("Output.java")
        Files.writeString(
            stub,
            "class Output { public static void main(String[] args) { " +
                "System.out.print(\"a\\000b\\nc\\r\\n\"); System.err.print(\"error\"); System.exit(3); } }",
        )

        val result = ProcessCapture().run(listOf(java, stub.toString()), directory, System.getenv(), null)

        assertEquals(3, result.exitCode)
        assertEquals("a\u0000b\nc\r\n", result.stdout)
        assertEquals("error", result.stderr)
        assertTrue(result.failures.isEmpty())
    }

    @Test
    fun `interrupted capture stops its child and restores interruption`() {
        val stub = directory.resolve("Waiting.java")
        Files.writeString(
            stub,
            "class Waiting { public static void main(String[] args) throws Exception { Thread.sleep(120000); } }",
        )
        var child: Process? = null
        val capture = ProcessCapture(beforeWait = {
            child = it
            Thread.currentThread().interrupt()
        })

        assertFailsWith<InterruptedException> {
            capture.run(listOf(java, stub.toString()), directory, System.getenv(), null)
        }

        assertTrue(Thread.currentThread().isInterrupted)
        assertFalse(checkNotNull(child).isAlive)
    }
}
