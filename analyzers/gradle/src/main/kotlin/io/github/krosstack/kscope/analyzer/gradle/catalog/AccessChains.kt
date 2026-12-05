package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.spi.worker.ScriptExpression

/**
 * The accessor names of a catalog expression. Only the no-argument forms that leave the value of the entry as it is
 * may follow the accessor: [unwraps] as calls and [properties] as reads; any other form is not an exact value.
 */
internal object AccessChains {
    val unwraps = setOf("get", "getOrNull", "getPluginId", "asProvider", "toInt", "toInteger", "toString")
    val properties = setOf("orNull", "pluginId")

    fun segmentsOf(expression: ScriptExpression): List<String>? = chainOf(expression)?.segments

    fun isUnwrap(expression: ScriptExpression.Call): Boolean = expression.call.name in unwraps &&
        !expression.call.hasLambda && expression.call.arguments.isEmpty() && expression.call.body.isEmpty() &&
        expression.call.assignments.isEmpty()

    private class Chain(val segments: List<String>, val unwrapped: Boolean)

    private fun chainOf(expression: ScriptExpression): Chain? = when (expression) {
        is ScriptExpression.Access -> {
            val receiver = expression.receiver
            if (receiver == null) Chain(listOf(expression.name), false) else chainOf(receiver)?.next(expression.name)
        }

        is ScriptExpression.Call -> expression.receiver?.takeIf { isUnwrap(expression) }?.let(::chainOf)
            ?.let { Chain(it.segments, true) }

        else -> null
    }

    private fun Chain.next(name: String): Chain? = when {
        !unwrapped -> Chain(segments + name, false)
        name in properties -> this
        else -> null
    }
}
