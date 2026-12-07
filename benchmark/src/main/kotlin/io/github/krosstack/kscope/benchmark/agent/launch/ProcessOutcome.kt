package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.agent.telemetry.TimedLine

internal class ProcessOutcome(
    val exitCode: Int?,
    val timedOut: Boolean,
    val wallMs: Long,
    val lines: List<TimedLine>,
    val failures: List<ProcessFailure> = emptyList(),
) {
    val startFailure: String? = failures.firstOrNull { it.phase == ProcessPhase.START_COMMAND }?.detail
    val failureDetail: String? = failures.takeIf { it.isNotEmpty() }?.joinToString { "${it.phase}: ${it.detail}" }
}

internal enum class ProcessPhase {
    PREPARE_FILES,
    START_SUPERVISOR,
    ESTABLISH_CONTAINMENT,
    RELEASE_COMMAND,
    START_COMMAND,
    COLLECT_OUTPUT,
    WAIT,
    CLEANUP_PROCESSES,
    CLEANUP_FILES,
}

internal data class ProcessFailure(val phase: ProcessPhase, val detail: String)
