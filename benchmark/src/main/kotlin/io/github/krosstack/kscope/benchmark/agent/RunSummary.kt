package io.github.krosstack.kscope.benchmark.agent

internal class RunSummary(
    val completed: List<String>,
    val failed: List<String>,
    val reused: List<String>,
    val notStarted: List<String>,
    val mismatches: List<String>,
) {
    val clean: Boolean get() = failed.isEmpty() && notStarted.isEmpty() && mismatches.isEmpty()
}
