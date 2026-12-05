package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.TemporaryTree
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ProcessRunnerDescendantTest {
    private val directory = Files.createTempDirectory("kscope-descendant-test")
    private val tree = ProcessTreeFixture(directory)

    @AfterTest
    fun cleanUp() {
        tree.cleanUp()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `descendants are stopped when their parents exit before observation`() {
        val runner = ProcessRunner(beforeObservation = {
            tree.releaseParent()
            tree.awaitParentExit()
        })

        val outcome = runner.run(tree.spec(), directory.resolve("stdout.txt"), Duration.ofSeconds(60))

        assertEquals(0, outcome.exitCode)
        assertEquals(listOf("orphaned"), outcome.lines.map { it.text })
        assertFalse(tree.leafIsAlive())
    }

    @Test
    fun `descendants are stopped when their parents exit during observation`() {
        val runner = ProcessRunner(observeExit = { process, _ ->
            val exit = process.onExit()
            tree.releaseParent()
            tree.awaitParentExit()
            exit.get(30, TimeUnit.SECONDS)
            true
        })

        val outcome = runner.run(tree.spec(), directory.resolve("stdout.txt"), Duration.ofSeconds(60))

        assertEquals(0, outcome.exitCode)
        assertEquals(listOf("orphaned"), outcome.lines.map { it.text })
        assertFalse(tree.leafIsAlive())
    }

    @Test
    fun `a process without descendants keeps its output and exit status`() {
        val outcome = ProcessRunner().run(tree.spec("empty"), directory.resolve("stdout.txt"), Duration.ofSeconds(60))

        assertEquals(0, outcome.exitCode)
        assertFalse(outcome.timedOut)
        assertEquals(listOf("empty"), outcome.lines.map { it.text })
    }

    @Test
    fun `failed exit observation still stops orphaned descendants`() {
        val runner = ProcessRunner(observeExit = { _, _ ->
            tree.releaseParent()
            tree.awaitOrphan()
            error("observation failed")
        })

        assertFailsWith<IllegalStateException> {
            runner.run(tree.spec("timeout"), directory.resolve("stdout.txt"), Duration.ofSeconds(60))
        }

        assertFalse(tree.leafIsAlive())
    }
}
