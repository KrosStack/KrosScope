package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.agent.launch.LinePump
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessOutcome
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.containment.ContainedProcess
import io.github.krosstack.kscope.benchmark.agent.telemetry.TimedLine
import java.io.Closeable
import java.io.IOException
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit

internal class ProcessExecution(private val contained: ContainedProcess, private val startedAt: Long) : Closeable {
    private val failures = ProcessFailures()
    private var pump: LinePump? = null
    private var lines = emptyList<TimedLine>()
    private var exitCode: Int? = null
    private var timedOut = false
    private var commandFinished = false

    fun run(stdout: Path, timeout: Duration, observe: (Process, Long) -> Boolean): ProcessOutcome {
        try {
            use {
                pump = LinePump(contained.process.inputStream, stdout, startedAt)
                val released = failures.attempt(ProcessPhase.RELEASE_COMMAND) { contained.release() }
                if (released == false) {
                    failures.record(
                        ProcessPhase.ESTABLISH_CONTAINMENT,
                        IOException("Process containment startup timed out"),
                    )
                }
                if (released == true) observe(timeout, observe)
            }
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw error
        }
        val wallMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        return ProcessOutcome(exitCode, timedOut, wallMs, lines, failures.snapshot())
    }

    private fun observe(timeout: Duration, observe: (Process, Long) -> Boolean) {
        val finished = failures.attempt(ProcessPhase.WAIT) {
            observe(contained.process, timeout.toMillis().coerceAtLeast(1))
        } ?: return
        timedOut = !finished
        commandFinished = finished
    }

    override fun close() {
        try {
            Closeable { failures.addAll(contained.cleanup()) }.use {
                if (commandFinished) failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, contained::awaitShutdown)
                failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, contained::terminate)
                failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, contained::awaitShutdown)
                collectResult()
                failures.cleanup(ProcessPhase.COLLECT_OUTPUT) {
                    pump?.let { collector ->
                        lines = collector.finish()
                        failures.addAll(collector.failures())
                    }
                }
            }
        } finally {
            failures.restoreInterrupt()
        }
    }

    private fun collectResult() {
        if (!commandFinished && !contained.hasResult) return
        failures.cleanup(ProcessPhase.WAIT) {
            val result = contained.result()
            if (commandFinished) exitCode = result.exitCode
            failures.addAll(result.failures)
        }
    }
}
