package io.github.krosstack.kscope.benchmark

import io.github.krosstack.kscope.benchmark.agent.Arm

internal class ReportOptions(val flags: AgentFlags, val arms: List<Arm>) {
    companion object {
        private val VALUED = setOf("--input", "--out", "--tasks", "--arms", "--repeats", "--only")

        fun parse(args: List<String>): ReportOptions? {
            val flags = AgentFlags.parse(args, VALUED, emptySet())
            val arms = AgentOptionParsing.arms(flags?.value("--arms"))
            val complete = flags?.takeIf { it.value("--input") != null && it.value("--out") != null }
            return complete?.let { arms?.let { selected -> ReportOptions(complete, selected) } }
        }
    }
}
