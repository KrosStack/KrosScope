package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@EnabledOnOs(OS.LINUX, OS.MAC)
class UnixSupervisorExitTest {
    private val directory = Files.createTempDirectory("kscope-unix-supervisor-test")
    private val tree = UnixProcessTreeFixture(directory)

    @AfterTest
    fun cleanUp() {
        tree.cleanUp()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `closing after supervisor exit still releases its established process group`() {
        val contained = ContainedProcess.start(tree.spec("attached"))
        val leaf = contained.use {
            assertTrue(it.release())
            tree.await("ready")
            val child = tree.handle("leaf")
            it.process.destroyForcibly()
            assertTrue(it.process.waitFor(30, TimeUnit.SECONDS))
            child
        }

        tree.awaitStopped(leaf)
        assertFalse(leaf.isAlive)
    }

    @Test
    fun `run releases the group after a terminated supervisor is observed`() {
        var leaf: ProcessHandle? = null
        val runner = ProcessRunner(observeExit = { process, _ ->
            tree.await("ready")
            leaf = tree.handle("leaf")
            process.destroy()
            process.waitFor(30, TimeUnit.SECONDS)
        })

        val outcome = runner.run(tree.spec("attached"), directory.resolve("stdout"), Duration.ofSeconds(60))

        assertNull(outcome.startFailure)
        assertTrue(outcome.failures.any { it.phase == ProcessPhase.WAIT })
        val child = assertNotNull(leaf)
        tree.awaitStopped(child)
        assertFalse(child.isAlive)
    }
}
