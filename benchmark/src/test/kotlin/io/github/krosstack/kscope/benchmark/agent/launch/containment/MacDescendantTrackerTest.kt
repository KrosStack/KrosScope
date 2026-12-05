package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@EnabledOnOs(OS.MAC)
class MacDescendantTrackerTest {
    private val directory = Files.createTempDirectory("kscope-mac-descendants-test")
    private val tree = UnixProcessTreeFixture(directory)

    @AfterTest
    fun cleanUp() {
        tree.cleanUp()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `observed detached descendants are stopped after their ancestors exit`() {
        val spec = tree.spec("observed")
        val process = ProcessBuilder(spec.command).directory(directory.toFile())
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(checkNotNull(spec.stderr).toFile()).start()
        try {
            DescendantTracker(process).use { tracker ->
                tree.await("leaf.pid")
                val leaf = tree.handle("leaf")
                val worker = tree.handle("worker")
                tracker.observe()
                tree.signal("release-middle")
                tree.await("ready")
                tree.signal("finish")
                assertTrue(process.waitFor(30, TimeUnit.SECONDS))
                tracker.close()

                tree.awaitStopped(leaf)
                tree.awaitStopped(worker)
                assertFalse(leaf.isAlive)
                assertFalse(worker.isAlive)
            }
        } finally {
            process.destroyForcibly()
            assertTrue(process.waitFor(30, TimeUnit.SECONDS))
        }
    }
}
