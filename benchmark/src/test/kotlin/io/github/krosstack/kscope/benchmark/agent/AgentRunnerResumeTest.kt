package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.launch.ReferenceExecutor
import io.github.krosstack.kscope.benchmark.agent.verification.Verifier
import io.github.krosstack.kscope.benchmark.agent.workspace.ContextPreparer
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import io.github.krosstack.kscope.context.TokenEstimators
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

internal class AgentRunnerResumeTest : AgentRunnerFixture() {
    @Test
    fun `keep failed reuses a forbidden workspace failure with unchanged inputs`() {
        val task = prepare()
        Files.writeString(source.resolve("AGENTS.md"), "instructions\n")
        git.output(source, "add", "-A")
        val store = RunStore(out)
        val runner = AgentRunner(settings(keepFailed = true), store, single(NoopExecutor(), store)) {}

        val first = runner.run(listOf(task), false)
        val resumed = runner.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), first.failed)
        assertEquals(
            RunFailure(FailureCode.WORKSPACE_ERROR, "The workspace copy holds forbidden entries: AGENTS.md"),
            store.load("T01-A-r1")?.failure,
        )
        assertEquals(listOf("T01-A-r1"), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.failed)
        assertEquals(emptyList(), resumed.completed)
    }

    @Test
    fun `keep failed reuses a forbidden workspace failure from bounded preparation`() {
        val task = prepare()
        Files.writeString(source.resolve("AGENTS.md"), "instructions\n")
        git.output(source, "add", "-A")
        val store = RunStore(out)
        val runner = AgentRunner(
            settings(cap = Duration.ofMinutes(1), keepFailed = true),
            store,
            single(NoopExecutor(), store),
        ) {}

        val first = runner.run(listOf(task), false)
        val resumed = runner.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), first.failed)
        assertEquals(FailureCode.WORKSPACE_ERROR, store.load("T01-A-r1")?.failure?.code)
        assertEquals(listOf("T01-A-r1"), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.failed)
        assertEquals(emptyList(), resumed.completed)
    }

    @Test
    fun `a log setup failure keeps the copied snapshot when the source index changes`() {
        val task = prepare()
        val store = RunStore(out)
        val before = single(NoopExecutor(), store).inputsOf(task)
        val environment = RunEnvironment(
            source,
            temp,
            {
                Files.writeString(source.resolve("src/Greeting.txt"), "new index\n")
                git.output(source, "add", "-A")
                throw IOException("logs unavailable")
            },
            keepWorkspaces = false,
        )
        val attempt = SingleRun(
            environment,
            NoopExecutor(),
            FakeVerifier(),
            ContextPreparer(2000, TokenEstimators.create()),
        )

        val record = attempt.execute(task, Arm.A, 1, Duration.ofMinutes(1))

        assertEquals(RunFailure(FailureCode.WORKSPACE_ERROR, "logs unavailable"), record.failure)
        assertEquals(before, record.inputs)
        store.save(record)
        val resumed = AgentRunner(settings(keepFailed = true), store, single(NoopExecutor(), store)) {}
            .run(listOf(task), false)
        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.completed)
    }

    @Test
    fun `keep failed reuses a caught verification failure with unchanged inputs`() {
        val task = prepare()
        val store = RunStore(out)
        val single = single(NoopExecutor(), store, failingVerifier())
        val runner = AgentRunner(settings(keepFailed = true), store, single) {}

        val first = runner.run(listOf(task), false)
        val resumed = runner.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), first.failed)
        assertEquals(
            RunFailure(FailureCode.WORKSPACE_ERROR, "verification unavailable"),
            store.load("T01-A-r1")?.failure,
        )
        assertEquals(listOf("T01-A-r1"), resumed.reused)
        assertEquals(emptyList(), resumed.completed)
    }

    @Test
    fun `a caught failure keeps the prepared snapshot when the source is staged during execution`() {
        val task = prepare()
        val store = RunStore(out)
        val before = single(NoopExecutor(), store).inputsOf(task)
        val executor = CallbackExecutor {
            Files.writeString(source.resolve("src/Greeting.txt"), "new index\n")
            git.output(source, "add", "-A")
        }

        val record = single(executor, store, failingVerifier()).execute(task, Arm.A, 1, Duration.ofMinutes(1))

        assertEquals(RunStatus.FAILED, record.status)
        assertEquals(before, record.inputs)
        store.save(record)
        val resumed = AgentRunner(settings(keepFailed = true), store, single(NoopExecutor(), store)) {}
            .run(listOf(task), false)
        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.completed)
    }

    @Test
    fun `a completed run is run again when the indexed source or the task package changed`() {
        val task = prepare()
        val store = RunStore(out)

        fun issue() = AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), true)
        issue()

        assertEquals(listOf("T01-A-r1"), issue().reused)

        Files.writeString(task.hiddenTests.resolve("src/HiddenTest.txt"), "changed hidden\n")
        assertEquals(listOf("T01-A-r1"), issue().completed)
        assertEquals(listOf("T01-A-r1"), issue().reused)

        Files.writeString(source.resolve("src/Greeting.txt"), "hello again\n")
        git.output(source, "add", "-A")
        val afterSource = issue()
        assertEquals(emptyList(), afterSource.reused)
        assertEquals(listOf("T01-A-r1"), afterSource.completed)
    }

    @Test
    fun `a record from before runs were bound to their inputs is run again`() {
        val task = prepare()
        val store = RunStore(out)
        AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), true)
        store.save(assertNotNull(store.load("T01-A-r1")).copy(inputs = ""))

        val again = AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), true)

        assertEquals(listOf("T01-A-r1"), again.completed)
    }

    @Test
    fun `a dry run that contradicts its stand-in stays a mismatch when the command is issued again`() {
        val task = prepare()
        val header = "diff --git a/src/Greeting.txt b/src/Greeting.txt\n" +
            "--- a/src/Greeting.txt\n+++ b/src/Greeting.txt\n"
        Files.writeString(task.referencePatch, header + "@@ -1 +1 @@\n-hello\n+hullo\n")
        val store = RunStore(out)

        fun issue() = AgentRunner(settings(), store, single(ReferenceExecutor(), store)) {}.run(listOf(task), true)
        val first = issue()
        val again = issue()

        assertEquals(RunStatus.COMPLETED, store.load("T01-A-r1")?.status)
        assertFalse(first.clean)
        assertEquals(listOf("T01-A-r1"), again.reused)
        assertEquals(first.mismatches, again.mismatches)
        assertFalse(again.clean)
    }

    private fun failingVerifier() = object : Verifier {
        override fun verify(
            task: AgentTask,
            workspace: Workspace,
            logDirectory: Path,
            limit: Duration?,
        ): VerificationRecord = throw IOException("verification unavailable")
    }
}
