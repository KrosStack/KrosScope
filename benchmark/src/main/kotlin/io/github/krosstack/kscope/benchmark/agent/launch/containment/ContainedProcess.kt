package io.github.krosstack.kscope.benchmark.agent.launch.containment

import com.sun.jna.Native
import io.github.krosstack.kscope.benchmark.agent.launch.LiveProcesses
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessOutcome
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessFailures
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

internal class ContainedProcess private constructor(val process: Process, private val files: SupervisorFiles) :
    Closeable {
    private val unix = !System.getProperty("os.name").startsWith("Windows")
    private val descendants = if (unix) DescendantTracker(process) else null
    private var terminated = false
    val hasResult: Boolean get() = Files.exists(files.result)

    fun release(): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(STARTUP_SECONDS)
        while (process.isAlive && !Files.exists(files.ready)) {
            val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
            if (remaining <= 0) return false
            process.waitFor(remaining.coerceAtMost(READY_POLL_MILLIS), TimeUnit.MILLISECONDS)
        }
        if (process.isAlive && Files.exists(files.ready)) {
            process.outputStream.write(ProcessSupervisor.START)
            process.outputStream.close()
        }
        return true
    }

    fun awaitCommand(millis: Long): Boolean {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis)
        while (process.isAlive && !hasResult) {
            val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
            if (remaining <= 0) return hasResult || !process.isAlive
            process.waitFor(remaining.coerceAtMost(READY_POLL_MILLIS), TimeUnit.MILLISECONDS)
        }
        return true
    }

    fun awaitShutdown() {
        if (!process.waitFor(GRACE_SECONDS, TimeUnit.SECONDS)) throw IOException("Process supervisor did not stop")
    }

    fun result(): ProcessOutcome {
        val result = files.outcome()
        if (result.exitCode != null || result.failures.isNotEmpty()) return result
        val failure = ProcessFailure(
            ProcessPhase.WAIT,
            "Process supervisor exited without a result (exit ${process.exitValue()})",
        )
        return ProcessOutcome(null, false, 0, emptyList(), listOf(failure))
    }

    @Synchronized
    fun terminate() {
        if (terminated) return
        Closeable { process.toHandle().destroyForcibly() }.use {
            if (unix && Files.exists(files.ready)) terminateUnix() else descendants?.close()
        }
        terminated = true
    }

    override fun close() {
        val failures = cleanup()
        if (failures.isNotEmpty()) throw IOException(failures.joinToString { "${it.phase}: ${it.detail}" })
    }

    @Synchronized
    fun cleanup(): List<ProcessFailure> {
        val failures = ProcessFailures()
        try {
            Closeable { failures.cleanup(ProcessPhase.CLEANUP_FILES, files::delete) }.use {
                Closeable { closeStreams(failures) }.use {
                    failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, ::terminate)
                    failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, ::awaitShutdown)
                }
            }
        } finally {
            LiveProcesses.remove(this)
            failures.restoreInterrupt()
        }
        return failures.snapshot()
    }

    private fun closeStreams(failures: ProcessFailures) {
        Closeable { failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { process.outputStream.close() } }.use {
            Closeable { failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { process.errorStream.close() } }.use {
                failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { process.inputStream.close() }
            }
        }
    }

    private fun terminateUnix() {
        Closeable { UnixProcessGroup.terminate(process.pid()) }.use {
            Closeable { descendants?.close() }.use {
                if (process.isAlive) {
                    UnixProcessGroup.requestTermination(process.pid())
                    process.waitFor(GRACE_SECONDS, TimeUnit.SECONDS)
                }
            }
        }
    }

    companion object {
        private const val READY_POLL_MILLIS = 10L
        private const val STARTUP_SECONDS = 15L
        private const val GRACE_SECONDS = 15L

        fun start(
            spec: ProcessSpec,
            createFiles: () -> SupervisorFiles = { SupervisorFiles(Files.createTempDirectory("kscope-process")) },
            startSupervisor: (ProcessBuilder) -> Process = { it.start() },
        ): ContainedProcess = LiveProcesses.acquire { launch(spec, createFiles, startSupervisor) }

        private fun launch(
            spec: ProcessSpec,
            createFiles: () -> SupervisorFiles,
            startSupervisor: (ProcessBuilder) -> Process,
        ): ContainedProcess {
            val failures = ProcessFailures()
            failures.attempt(ProcessPhase.START_COMMAND) { spec.command }
                ?: throw ProcessStartException(failures.snapshot())
            val files = failures.attempt(ProcessPhase.PREPARE_FILES, createFiles)
                ?: throw ProcessStartException(failures.snapshot())
            var process: Process? = null
            var contained: ContainedProcess? = null
            Closeable { if (contained == null) releaseFailedStart(process, files, failures) }.use {
                val prepared = failures.attempt(ProcessPhase.PREPARE_FILES) { files.writeRequest(spec) }
                if (prepared != null) {
                    process = failures.attempt(ProcessPhase.START_SUPERVISOR) { startSupervisor(builder(spec, files)) }
                }
                process?.let { child -> contained = ContainedProcess(child, files) }
            }
            return checkNotNull(contained)
        }

        private fun releaseFailedStart(process: Process?, files: SupervisorFiles, failures: ProcessFailures) {
            try {
                Closeable { failures.cleanup(ProcessPhase.CLEANUP_FILES, files::delete) }.use {
                    process?.let { child ->
                        failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) {
                            LiveProcesses.terminate(child)
                            child.waitFor(GRACE_SECONDS, TimeUnit.SECONDS)
                        }
                    }
                }
            } finally {
                failures.restoreInterrupt()
            }
            if (failures.snapshot().isNotEmpty()) throw ProcessStartException(failures.snapshot())
        }

        private fun builder(spec: ProcessSpec, files: SupervisorFiles): ProcessBuilder =
            ProcessBuilder(command(files.directory)).directory(spec.directory.toFile()).apply {
                environment().clear()
                environment().putAll(spec.environment)
                spec.stderr?.let { redirectError(it.toFile()) }
            }

        private fun command(directory: Path): List<String> {
            val name = if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java"
            val java = Path.of(System.getProperty("java.home"), "bin", name).toAbsolutePath().normalize()
            val classpath = listOf(ProcessSupervisor::class.java, Unit::class.java, Native::class.java)
                .map { Path.of(it.protectionDomain.codeSource.location.toURI()).toString() }
                .distinct().joinToString(File.pathSeparator)
            return listOf(java.toString(), "-cp", classpath, ProcessSupervisor::class.java.name, directory.toString())
        }
    }
}
