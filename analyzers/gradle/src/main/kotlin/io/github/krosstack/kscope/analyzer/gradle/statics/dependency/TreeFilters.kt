package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

internal object TreeFilters {
    fun of(arguments: Map<String, ScriptExpression>, call: ScriptCall): TreePatterns? {
        if (call.assignments.isNotEmpty()) return null
        val include = patterns(arguments, "include")
        val exclude = patterns(arguments, "exclude")
        val calls = call.body.map { child -> child.name to calledPatterns(child) }
        return if (include == null || exclude == null || calls.any { it.second == null }) {
            null
        } else {
            TreePatterns(
                include + calls.filter { it.first == "include" }.flatMap { it.second.orEmpty() },
                exclude + calls.filter { it.first == "exclude" }.flatMap { it.second.orEmpty() },
            )
        }
    }

    private fun patterns(arguments: Map<String, ScriptExpression>, key: String): List<String>? {
        val expression = arguments[key] ?: return emptyList()
        return NotationValues.strings(expression)?.takeIf(::readable)
    }

    private fun calledPatterns(call: ScriptCall): List<String>? {
        val isPatternCall = !call.hasLambda && call.receiver == null && call.name in setOf("include", "exclude")
        if (!isPatternCall || call.body.isNotEmpty() || call.assignments.isNotEmpty()) {
            return null
        }
        val values = call.arguments.map { NotationValues.string(it.structure) }
        return values.filterNotNull().takeIf { null !in values && readable(it) }
    }

    private fun readable(patterns: List<String>): Boolean = patterns.none { pattern ->
        pattern.isBlank() || '$' in pattern || '\\' in pattern || pattern.any { it.isISOControl() }
    }
}
