package io.github.krosstack.kscope.benchmark.agent.verification

internal object ValidationReport {
    fun markdown(results: List<TaskValidationResult>): String = buildString {
        appendLine("# Agent task validation")
        appendLine()
        appendLine("| Task | Valid | Base fails | Reference passes | Verify seconds (base / reference) |")
        appendLine("|---|---|---|---|---|")
        results.forEach { result ->
            val attempts = result.attempts
            val seconds = "${attempts.joinToString(", ") { it.baseSeconds.toString() }} / " +
                attempts.joinToString(", ") { it.referenceSeconds.toString() }
            appendLine(
                "| ${result.taskId} | ${if (result.valid) "yes" else "NO"} | " +
                    "${verdictCount(attempts.map { it.baseFails })} | " +
                    "${verdictCount(attempts.map { it.referencePasses })} | $seconds |",
            )
        }
        results.filter { it.problems.isNotEmpty() }.forEach { result ->
            appendLine()
            appendLine("## ${result.taskId} problems")
            result.problems.forEach { appendLine("- $it") }
        }
    }

    private fun verdictCount(verdicts: List<Boolean?>): String {
        val absent = verdicts.count { it == null }
        val count = "${verdicts.count { it == true }}/${verdicts.size}"
        return if (absent == 0) count else "$count; $absent no verdict"
    }
}
