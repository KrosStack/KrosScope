package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.workspace.ContextPreparer
import io.github.krosstack.kscope.context.TokenEstimators
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class AgentRunLockProbeTest : AgentRunnerFixture() {
    @Test
    fun `a second runner cannot execute a missing run while its directory is in use`() {
        val task = prepare()
        val firstStore = RunStore(out)
        val otherStore = RunStore(out)
        val other = SingleRun(
            RunEnvironment(source, base.resolve("other"), otherStore::logDirectory, keepWorkspaces = false),
            NoopExecutor(),
            FakeVerifier(),
            ContextPreparer(2000, TokenEstimators.create()),
        )
        val executor = CallbackExecutor {
            val runner = AgentRunner(settings(), otherStore, other) {}
            assertFailsWith<IllegalStateException> { runner.run(listOf(task), false) }
        }

        val result = AgentRunner(settings(), firstStore, single(executor, firstStore)) {}.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), result.completed)
        assertEquals(RunStatus.COMPLETED, firstStore.load("T01-A-r1")?.status)
    }

    @Test
    fun `a directory cannot be first bound while a runner owns it`() {
        val task = prepare()
        val store = RunStore(out)
        val binding = RunBinding(
            agent = "claude",
            model = "model",
            budget = 2000,
            estimator = "estimator",
            promptVersion = "prompt",
            dryRun = false,
        )
        val executor = CallbackExecutor {
            assertFailsWith<IllegalStateException> { RunStore(out).bind(binding) }
        }

        AgentRunner(settings(), store, single(executor, store)) {}.run(listOf(task), false)

        assertEquals(null, store.binding())
        assertEquals(null, store.bind(binding))
        assertEquals(binding, store.binding())
    }
}
