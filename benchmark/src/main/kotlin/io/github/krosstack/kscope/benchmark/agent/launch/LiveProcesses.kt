package io.github.krosstack.kscope.benchmark.agent.launch

import java.io.Closeable
import java.io.IOException

internal object LiveProcesses {
    private val resources = mutableMapOf<Closeable, () -> Unit>()
    private var shuttingDown = false

    init {
        Runtime.getRuntime().addShutdownHook(
            Thread {
                val entries = synchronized(this) {
                    shuttingDown = true
                    resources.entries.map { it.key to it.value }
                }
                close(entries.iterator())
            },
        )
    }

    @Synchronized
    fun <T : Closeable> acquire(factory: () -> T): T {
        if (shuttingDown) throw IOException("JVM is shutting down")
        val resource = factory()
        resources[resource] = resource::close
        return resource
    }

    @Synchronized
    fun remove(resource: Closeable) {
        resources -= resource
    }

    fun closeAll() {
        val interrupted = Thread.interrupted()
        try {
            val entries = synchronized(this) { resources.entries.map { it.key to it.value } }
            close(entries.iterator())
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
        }
    }

    private fun close(entries: Iterator<Pair<Closeable, () -> Unit>>) {
        if (!entries.hasNext()) return
        val (resource, cleanup) = entries.next()
        Closeable {
            try {
                cleanup()
            } catch (error: IOException) {
                System.err.println("Process cleanup failed: ${error.message}")
            } finally {
                remove(resource)
            }
        }.use { close(entries) }
    }

    fun terminate(process: Process) {
        val handle = process.toHandle()
        try {
            handle.descendants().use { descendants -> descendants.forEach { it.destroyForcibly() } }
        } finally {
            handle.destroyForcibly()
        }
    }
}
