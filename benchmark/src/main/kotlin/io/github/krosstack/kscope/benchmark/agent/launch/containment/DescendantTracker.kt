package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessFailures
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class DescendantTracker(private val process: Process) : Closeable {
    private val known = mutableSetOf<ProcessHandle>()
    private val observer = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "kscope-descendants").apply { isDaemon = true }
    }

    init {
        observer.scheduleWithFixedDelay(::observe, 0, POLL_MILLIS, TimeUnit.MILLISECONDS)
    }

    @Synchronized
    fun observe() {
        val roots = listOf(process.toHandle()) + known.filter { it.isAlive }
        roots.forEach { root -> root.descendants().use { known += it.toList() } }
    }

    override fun close() {
        val failures = ProcessFailures()
        try {
            failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) {
                observer.shutdownNow()
                if (!observer.awaitTermination(GRACE_SECONDS, TimeUnit.SECONDS)) {
                    throw IOException("Descendant observer did not stop")
                }
            }
            failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, ::observe)
            val survivors = synchronized(this) { known.filter { it.isAlive } }
            survivors.forEach { failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { it.destroyForcibly() } }
            survivors.forEach {
                failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { it.onExit().get(GRACE_SECONDS, TimeUnit.SECONDS) }
            }
        } finally {
            failures.restoreInterrupt()
        }
        failures.throwIfAny()
    }

    private companion object {
        const val POLL_MILLIS = 10L
        const val GRACE_SECONDS = 15L
    }
}
