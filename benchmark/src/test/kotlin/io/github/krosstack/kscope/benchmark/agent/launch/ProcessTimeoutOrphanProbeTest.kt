package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.TemporaryTree
import java.nio.file.Files
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProcessTimeoutOrphanProbeTest {
    private val directory = Files.createTempDirectory("kscope-timeout-orphan-test")
    private val tree = ProcessTreeFixture(directory)

    @AfterTest
    fun cleanUp() {
        tree.cleanUp()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `a timeout stops an unobserved grandchild whose parent has exited`() {
        val runner = ProcessRunner(observeExit = { _, _ ->
            tree.releaseParent()
            tree.awaitOrphan()
            false
        })

        val result = runner.run(tree.spec("timeout"), directory.resolve("stdout.txt"), Duration.ofSeconds(60))

        assertTrue(result.timedOut)
        assertNull(result.exitCode)
        assertEquals(listOf("orphaned"), result.lines.map { it.text })
        assertFalse(tree.leafIsAlive())
    }
}
