package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.agent.launch.containment.ContainedProcess
import io.github.krosstack.kscope.benchmark.agent.launch.containment.ProcessStartException
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessCapture
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessExecution
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit

internal class ProcessRunner(
    private val beforeObservation: () -> Unit = {},
    private val observeExit: ((Process, Long) -> Boolean)? = null,
) {
    fun run(spec: ProcessSpec, stdout: Path, timeout: Duration): ProcessOutcome {
        val startedAt = System.nanoTime()
        return try {
            val contained = ContainedProcess.start(spec)
            ProcessExecution(contained, startedAt).run(stdout, timeout) { process, millis ->
                beforeObservation()
                observeExit?.invoke(process, millis) ?: contained.awaitCommand(millis)
            }
        } catch (error: ProcessStartException) {
            val wallMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
            ProcessOutcome(null, false, wallMs, emptyList(), error.failures)
        }
    }

    fun capture(
        command: List<String>,
        directory: Path,
        environment: Map<String, String>,
        input: Path? = null,
    ): Captured = LiveProcesses.acquire { ProcessCapture() }.run(command, directory, environment, input)
}
