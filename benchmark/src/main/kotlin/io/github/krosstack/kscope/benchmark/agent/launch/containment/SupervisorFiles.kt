package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessOutcome
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessFailures
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.Properties

internal class SupervisorFiles(val directory: Path) {
    val ready: Path = directory.resolve("ready")
    val result: Path = directory.resolve("result")
    private val request = directory.resolve("request")

    fun writeRequest(spec: ProcessSpec) {
        val properties = Properties()
        properties.setProperty("count", spec.command.size.toString())
        spec.command.forEachIndexed { index, argument -> properties.setProperty("arg.$index", argument) }
        spec.stdin?.let { properties.setProperty("stdin", it.toAbsolutePath().toString()) }
        Files.newOutputStream(request).use { properties.store(it, null) }
    }

    fun builder(): ProcessBuilder {
        val properties = Properties()
        Files.newInputStream(request).use(properties::load)
        val command = List(properties.getProperty("count").toInt()) { properties.getProperty("arg.$it") }
        if (!Path.of(command.first()).isAbsolute) throw IOException("Supervisor executable must be an absolute path")
        val input = properties.getProperty("stdin") ?: if (System.getProperty("os.name").startsWith("Windows")) {
            "NUL"
        } else {
            "/dev/null"
        }
        return ProcessBuilder(command).inheritIO().redirectInput(Path.of(input).toFile())
    }

    @Synchronized
    fun writeResult(key: String, value: String) {
        val properties = readResult()
        properties.setProperty(key, value)
        storeResult(properties)
    }

    @Synchronized
    fun writeFailure(phase: ProcessPhase, error: IOException) {
        val properties = readResult()
        appendFailure(properties, phase, error)
        error.suppressed.forEach { appendFailure(properties, ProcessPhase.CLEANUP_PROCESSES, it) }
        storeResult(properties)
    }

    private fun appendFailure(properties: Properties, phase: ProcessPhase, error: Throwable) {
        val count = properties.getProperty("failures", "0").toInt()
        properties.setProperty("phase.$count", phase.name)
        properties.setProperty("error.$count", error.message ?: error.javaClass.simpleName)
        properties.setProperty("failures", (count + 1).toString())
    }

    fun outcome(): ProcessOutcome {
        val properties = readResult()
        val count = properties.getProperty("failures", "0").toIntOrNull()?.takeIf { it >= 0 }
            ?: throw IOException("Invalid supervisor failure count")
        val failures = List(count) { index -> readFailure(properties, index) }
        val exit = properties.getProperty("exit")?.let {
            it.toIntOrNull() ?: throw IOException("Invalid supervisor exit code")
        }
        return ProcessOutcome(exit, false, 0, emptyList(), failures)
    }

    private fun readFailure(properties: Properties, index: Int): ProcessFailure {
        val phase = ProcessPhase.entries.firstOrNull { it.name == properties.getProperty("phase.$index") }
            ?: throw IOException("Invalid supervisor failure phase")
        val detail = properties.getProperty("error.$index")
            ?: throw IOException("Missing supervisor failure detail")
        return ProcessFailure(phase, detail)
    }

    private fun storeResult(properties: Properties) {
        val pending = directory.resolve("pending")
        Files.newOutputStream(pending).use { properties.store(it, null) }
        Files.move(pending, result, ATOMIC_MOVE)
    }

    fun readResult(): Properties {
        val properties = Properties()
        if (Files.exists(result)) Files.newInputStream(result).use(properties::load)
        return properties
    }

    fun delete() {
        if (!Files.exists(directory)) return
        val failures = ProcessFailures()
        Files.list(directory).use { paths ->
            paths.forEach { path -> failures.cleanup(ProcessPhase.CLEANUP_FILES) { Files.deleteIfExists(path) } }
        }
        failures.cleanup(ProcessPhase.CLEANUP_FILES) { Files.deleteIfExists(directory) }
        val errors = failures.snapshot()
        if (errors.isNotEmpty()) throw IOException(errors.joinToString { it.detail })
    }
}
