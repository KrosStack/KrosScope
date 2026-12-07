package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@EnabledOnOs(OS.LINUX)
class LinuxProcessContainmentTest {
    private val directory = Files.createTempDirectory("kscope-linux-containment-test")
    private val tree = UnixProcessTreeFixture(directory)

    @AfterTest
    fun cleanUp() {
        tree.cleanUp()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `completion stops a detached orphan adopted by the supervisor`() {
        var leaf: ProcessHandle? = null
        val runner = ProcessRunner(observeExit = { process, _ ->
            tree.await("ready")
            val detached = tree.handle("leaf")
            leaf = detached
            assertEquals(process.pid(), detached.parent().orElseThrow().pid())
            tree.signal("finish")
            process.waitFor(30, TimeUnit.SECONDS)
        })

        val outcome = runner.run(tree.spec(), directory.resolve("stdout"), Duration.ofSeconds(60))

        assertEquals(0, outcome.exitCode)
        assertEquals(listOf("completed"), outcome.lines.map { it.text })
        assertStopped(assertNotNull(leaf))
        assertDescendantsStopped()
    }

    @Test
    fun `timeout stops a detached orphan in another session`() {
        val runner = ProcessRunner(observeExit = { _, _ ->
            tree.await("ready")
            false
        })

        val outcome = runner.run(tree.spec(), directory.resolve("stdout"), Duration.ofSeconds(60))

        assertTrue(outcome.timedOut)
        assertNull(outcome.exitCode)
        assertDescendantsStopped()
    }

    @Test
    fun `failed observation stops a detached orphan in another session`() {
        val runner = ProcessRunner(observeExit = { _, _ ->
            tree.await("ready")
            error("observation failed")
        })

        assertFailsWith<IllegalStateException> {
            runner.run(tree.spec(), directory.resolve("stdout"), Duration.ofSeconds(60))
        }

        assertDescendantsStopped()
    }

    @Test
    fun `SIGTERM of the supervisor stops detached descendants before it exits`() {
        val contained = ContainedProcess.start(tree.spec())
        contained.use {
            assertTrue(it.release())
            tree.await("ready")
            val leaf = tree.handle("leaf")

            it.process.destroy()

            assertTrue(it.process.waitFor(30, TimeUnit.SECONDS))
            assertStopped(leaf)
            assertDescendantsStopped()
        }
    }

    private fun assertStopped(handle: ProcessHandle) {
        tree.awaitStopped(handle)
        assertFalse(handle.isAlive)
    }

    private fun assertDescendantsStopped() {
        listOf("leaf", "worker").forEach { name ->
            ProcessHandle.of(Files.readString(directory.resolve("$name.pid")).toLong()).ifPresent(::assertStopped)
        }
    }
}
