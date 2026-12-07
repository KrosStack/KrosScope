package io.github.krosstack.kscope.analyzer.gradle.script

import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

private val controlKeywords =
    setOf("if", "when", "for", "while", "do", "try", "return", "leave", "throw", "declaration", "unknown")

/** The calls of the blocks with this name that are not called on a receiver. */
internal fun List<ScriptCall>.blocks(name: String): List<ScriptCall> = filter { it.name == name && it.receiver == null }

/** The statements inside every block with this name. */
internal fun List<ScriptCall>.bodies(name: String): List<ScriptCall> = blocks(name).flatMap { it.body }

internal fun ScriptCall.positional(): List<ScriptArgument> = arguments.filter { it.name == null }

internal fun ScriptCall.firstLiteral(): String? = positional().firstOrNull()?.literal

internal fun ScriptCall.firstExpression(): String? = positional().firstOrNull()?.expression

internal fun ScriptCall.namedArgument(name: String): ScriptArgument? = arguments.firstOrNull { it.name == name }

internal fun ScriptCall.child(name: String): ScriptCall? = body.firstOrNull { it.receiver == null && it.name == name }

internal fun List<ScriptCall>.allCalls(): List<ScriptCall> = flatMap { listOf(it) + it.body.allCalls() }

/** Every call of the list, of the bodies below it and of the expressions any of them passes or assigns. */
internal fun List<ScriptCall>.everyCall(): List<ScriptCall> = flatMap { call ->
    val expressions = call.arguments.map { it.structure } + call.assignedValues.values.map { it.value.structure }
    listOf(call) + call.body.everyCall() + expressions.flatMap(::callsIn)
}

private fun callsIn(expression: ScriptExpression?): List<ScriptCall> = when (expression) {
    is ScriptExpression.Call -> listOf(expression.call).everyCall() + callsIn(expression.receiver)
    is ScriptExpression.Access -> callsIn(expression.receiver)
    is ScriptExpression.Sequence -> expression.values.flatMap(::callsIn)
    is ScriptExpression.Mapping -> expression.entries.flatMap { callsIn(it.structure) }
    is ScriptExpression.Entry -> callsIn(expression.key) + callsIn(expression.value)
    is ScriptExpression.Template -> expression.parts.flatMap(::callsIn)
    is ScriptExpression.Literal, ScriptExpression.Unknown, null -> emptyList()
}

/** Whether the call only announces a conditional or a loop whose calls follow it, as the Groovy outline lists them. */
internal fun ScriptCall.isControlMarker(): Boolean =
    receiver == null && name in controlKeywords && arguments.isEmpty() && body.isEmpty() && !hasLambda
