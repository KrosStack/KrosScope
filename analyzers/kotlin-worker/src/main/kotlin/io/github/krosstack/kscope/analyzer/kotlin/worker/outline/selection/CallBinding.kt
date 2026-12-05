package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.ExpressionReader
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.namedParameters
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.sourceCall
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunctionType
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter

internal class CallBinding(private val call: ScriptCall, statement: KtExpression, lines: LineIndex) {
    private val source = sourceCall(statement)
    private val arguments = source?.valueArguments?.filterNot { it is KtLambdaArgument }?.mapNotNull { argument ->
        argument.getArgumentExpression()?.let {
            ExpressionReader(lines).argument(argument.getArgumentName()?.asName?.asString(), it)
        }
    } ?: call.arguments
    private val spreads = source?.valueArguments?.filterNot { it is KtLambdaArgument }
        ?.map { it.getSpreadElement() != null }.orEmpty()
    private val trailing = source?.lambdaArguments.orEmpty()

    fun bind(function: KtNamedFunction, defaults: Set<Int> = emptySet()): Map<Int, List<ScriptArgument>>? =
        bind(function.namedParameters(), function.typeParameters.size, defaults)

    fun bind(type: KtFunctionType): Map<Int, List<ScriptArgument>>? {
        val parameters = type.parameters.map { ParameterSlot(it.name, optional = false, vararg = false) }
        return bindSlots(parameters, 0) ?: type.receiverTypeReference?.let {
            bindSlots(listOf(ParameterSlot(null, optional = false, vararg = false)) + parameters, 0)
        }
    }

    fun bind(
        parameters: List<KtParameter>,
        types: Int,
        defaults: Set<Int> = emptySet(),
    ): Map<Int, List<ScriptArgument>>? {
        val slots = parameters.mapIndexed { index, parameter ->
            ParameterSlot(parameter.name, parameter.hasDefaultValue() || index in defaults, parameter.isVarArg)
        }
        return bindSlots(slots, types)
    }

    private fun bindSlots(parameters: List<ParameterSlot>, types: Int): Map<Int, List<ScriptArgument>>? =
        if (call.typeArguments.isNotEmpty() && call.typeArguments.size != types) {
            null
        } else {
            ArgumentBinding(parameters).bind(arguments, spreads)?.takeIf {
                bindTrailing(it, parameters) && parameters.withIndex().all { (index, parameter) ->
                    index in it || !parameter.isRequired
                }
            }
        }

    private fun bindTrailing(bound: MutableMap<Int, List<ScriptArgument>>, parameters: List<ParameterSlot>): Boolean =
        when {
            trailing.isEmpty() -> true

            trailing.size != 1 || parameters.lastOrNull()?.vararg != false -> false

            parameters.lastIndex in bound -> false

            else -> {
                bound[parameters.lastIndex] = trailing.map { ScriptArgument(null, null, it.text) }
                true
            }
        }
}
