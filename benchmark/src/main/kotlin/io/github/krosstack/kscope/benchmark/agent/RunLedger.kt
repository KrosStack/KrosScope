package io.github.krosstack.kscope.benchmark.agent

internal class RunLedger {
    val completed = mutableListOf<String>()
    val failed = mutableListOf<String>()
    val reused = mutableListOf<String>()
    val notStarted = mutableListOf<String>()
    val mismatches = mutableListOf<String>()

    fun summary() = RunSummary(completed, failed, reused, notStarted, mismatches)
}
