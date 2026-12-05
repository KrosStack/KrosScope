package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import java.io.IOException
import java.io.UncheckedIOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeoutException

internal class ProcessFailures {
    private val recorded = mutableListOf<ProcessFailure>()
    private var interrupted = false

    @Synchronized
    fun snapshot(): List<ProcessFailure> = recorded.toList()

    @Synchronized
    fun record(phase: ProcessPhase, error: Exception) {
        recorded += ProcessFailure(phase, error.message ?: error.javaClass.simpleName)
        recorded += error.suppressed.map { ProcessFailure(phase, it.message ?: it.javaClass.simpleName) }
    }

    @Synchronized
    fun addAll(failures: List<ProcessFailure>) {
        recorded += failures
    }

    fun <T> attempt(phase: ProcessPhase, action: () -> T): T? = try {
        action()
    } catch (error: IOException) {
        record(phase, error)
        null
    } catch (error: UncheckedIOException) {
        record(phase, error)
        null
    }

    fun cleanup(phase: ProcessPhase, action: () -> Unit) {
        if (Thread.interrupted()) interrupted = true
        try {
            attempt(phase, action)
        } catch (error: InterruptedException) {
            interrupted = true
            record(phase, error)
        } catch (error: ExecutionException) {
            record(phase, error)
        } catch (error: TimeoutException) {
            record(phase, error)
        } catch (error: SecurityException) {
            record(phase, error)
        }
    }

    fun restoreInterrupt() {
        if (interrupted) Thread.currentThread().interrupt()
    }

    fun throwIfAny() {
        val errors = snapshot()
        if (errors.isEmpty()) return
        val first = errors.first()
        val failure = IOException("${first.phase}: ${first.detail}")
        errors.drop(1).forEach { failure.addSuppressed(IOException("${it.phase}: ${it.detail}")) }
        throw failure
    }
}
