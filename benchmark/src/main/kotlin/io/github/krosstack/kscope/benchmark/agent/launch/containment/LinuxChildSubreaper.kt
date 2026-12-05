package io.github.krosstack.kscope.benchmark.agent.launch.containment

import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessFailures
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class LinuxChildSubreaper : Closeable {
    private val process = ProcessHandle.current()

    init {
        if (library.getFunction("prctl").invokeInt(arrayOf<Any>(PR_SET_CHILD_SUBREAPER, 1L, 0L, 0L, 0L)) != 0) {
            throw IOException("prctl child subreaper failed with errno ${Native.getLastError()}")
        }
    }

    override fun close() {
        val failures = ProcessFailures()
        try {
            var children = children()
            while (children.isNotEmpty()) {
                children.forEach { failures.cleanup(ProcessPhase.CLEANUP_PROCESSES) { it.destroyForcibly() } }
                children.forEach {
                    failures.cleanup(
                        ProcessPhase.CLEANUP_PROCESSES,
                    ) { it.onExit().get(GRACE_SECONDS, TimeUnit.SECONDS) }
                }
                failures.cleanup(ProcessPhase.CLEANUP_PROCESSES, ::reapChildren)
                failures.throwIfAny()
                children = children()
            }
        } finally {
            failures.restoreInterrupt()
        }
    }

    private fun children(): List<ProcessHandle> = process.children().use { it.toList() }

    private fun reapChildren() {
        while (library.getFunction("waitpid").invokeInt(arrayOf<Any?>(-1, null, WNOHANG)) > 0) {
            continue
        }
    }

    private companion object {
        const val PR_SET_CHILD_SUBREAPER = 36
        const val WNOHANG = 1
        const val GRACE_SECONDS = 15L
        val library: NativeLibrary = NativeLibrary.getInstance("c")
    }
}
