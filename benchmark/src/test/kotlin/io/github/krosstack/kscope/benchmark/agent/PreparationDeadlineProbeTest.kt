package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import java.nio.file.Files
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PreparationDeadlineProbeTest : AgentRunnerFixture() {
    @Test
    fun `an expired global deadline prevents workspace and context preparation`() {
        val task = prepare()
        val store = RunStore(out)

        val result = single(NoopExecutor(), store).execute(
            task,
            Arm.B,
            1,
            Duration.ofMinutes(1),
            RunDeadline.after(Duration.ZERO),
        )

        assertEquals(RunStatus.FAILED, result.status)
        assertEquals(FailureCode.TIMEOUT, result.failure?.code)
        assertEquals(false, Files.exists(store.logDirectory(result.key).resolve("prompt.txt")))
    }
}
