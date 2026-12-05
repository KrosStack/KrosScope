package io.github.krosstack.kscope.benchmark.agent.launch

internal class Captured(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val failures: List<ProcessFailure> = emptyList(),
) {
    val succeeded: Boolean = exitCode == 0 && failures.isEmpty()
}
