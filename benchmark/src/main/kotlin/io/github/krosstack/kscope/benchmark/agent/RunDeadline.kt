package io.github.krosstack.kscope.benchmark.agent

import java.time.Duration

internal class RunDeadline private constructor(private val at: Long?) {
    val reached: Boolean get() = at != null && System.nanoTime() - at >= 0
    val remaining: Duration? get() = at?.let { Duration.ofNanos((it - System.nanoTime()).coerceAtLeast(0)) }

    fun limit(requested: Duration): Duration {
        val left = remaining ?: return requested
        return if (left < requested) left else requested
    }

    companion object {
        val NONE = RunDeadline(null)

        fun after(cap: Duration?): RunDeadline = cap?.let { RunDeadline(System.nanoTime() + it.toNanos()) } ?: NONE
    }
}
