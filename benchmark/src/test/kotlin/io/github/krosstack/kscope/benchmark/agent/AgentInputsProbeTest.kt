package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceFactory
import java.nio.file.Files
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class AgentInputsProbeTest : AgentRunnerFixture() {
    @Test
    fun `staging during execution cannot relabel the workspace that the agent received`() {
        val task = prepare()
        val store = RunStore(out)
        val before = single(NoopExecutor(), store).inputsOf(task)
        val executor = CallbackExecutor { request ->
            assertEquals("hello\n", Files.readString(request.workspace.root.resolve("src/Greeting.txt")))
            Files.writeString(source.resolve("src/Greeting.txt"), "new index\n")
            git.output(source, "add", "-A")
        }

        val record = single(executor, store).execute(task, Arm.A, 1, Duration.ofMinutes(1))

        assertEquals(RunStatus.COMPLETED, record.status)
        assertEquals(before, record.inputs)
        store.save(record)
        val resumed = AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), false)
        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.completed)
    }

    @Test
    fun `a reused runner checks the current index for each workspace`() {
        val task = prepare()
        val store = RunStore(out)
        val runner = AgentRunner(settings(), store, single(NoopExecutor(), store)) {}
        runner.run(listOf(task), false)
        Files.writeString(source.resolve("src/Greeting.txt"), "new index\n")
        git.output(source, "add", "-A")

        val resumed = runner.run(listOf(task), false)

        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.completed)
    }

    @Test
    fun `records made before snapshot binding are not reused`() {
        val task = prepare()
        val store = RunStore(out)
        val runner = AgentRunner(settings(), store, single(NoopExecutor(), store)) {}
        runner.run(listOf(task), false)
        val oldInputs = Fingerprint.of(
            sequenceOf(WorkspaceFactory(git).baseFingerprint(source), task.contentDigest())
                .map { it.toByteArray(Charsets.UTF_8) },
        )
        store.save(assertNotNull(store.load("T01-A-r1")).copy(inputs = oldInputs))

        val resumed = runner.run(listOf(task), false)

        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.completed)
    }
}
