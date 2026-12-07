package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.agent.launch.Captured
import io.github.krosstack.kscope.benchmark.agent.launch.LiveProcesses
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.containment.ContainedProcess
import java.io.Closeable
import java.io.IOException
import java.nio.file.Path

internal class ProcessCapture(private val beforeWait: (Process) -> Unit = {}) : Closeable {
    private val failures = ProcessFailures()
    private var contained: ContainedProcess? = null
    private var stdout: StreamCapture? = null
    private var stderr: StreamCapture? = null
    private var output = ""
    private var errors = ""
    private var exitCode: Int? = null
    private var closed = false

    fun run(command: List<String>, directory: Path, environment: Map<String, String>, input: Path?): Captured {
        try {
            use {
                val session = start(ProcessSpec(command, directory, environment, input, null))
                beforeWait(session.process)
                session.process.waitFor()
                val result = session.result()
                exitCode = result.exitCode
                failures.addAll(result.failures)
            }
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw error
        }
        if (exitCode == null) failures.throwIfAny()
        return Captured(checkNotNull(exitCode), output, errors, failures.snapshot())
    }

    @Synchronized
    private fun start(spec: ProcessSpec): ContainedProcess {
        if (closed) throw IOException("Capture is closed")
        val session = ContainedProcess.start(spec)
        contained = session
        stdout = StreamCapture(session.process.inputStream)
        stderr = StreamCapture(session.process.errorStream)
        if (!session.release()) throw IOException("Process containment startup timed out")
        return session
    }

    @Synchronized
    override fun close() {
        if (closed) return
        Closeable { releaseSession() }.use {
            Closeable { collectStreams() }.use {
                contained?.let { session -> failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, session::terminate) }
            }
        }
        if (exitCode == null) failures.throwIfAny()
    }

    private fun collectStreams() {
        Closeable { errors = collect(stderr) }.use { output = collect(stdout) }
    }

    private fun releaseSession() {
        try {
            contained?.let { failures.addAll(it.cleanup()) }
        } finally {
            closed = true
            LiveProcesses.remove(this)
            failures.restoreInterrupt()
        }
    }

    private fun collect(capture: StreamCapture?): String {
        if (capture == null) return ""
        return try {
            capture.finish()
        } finally {
            failures.addAll(capture.failures())
        }
    }
}
