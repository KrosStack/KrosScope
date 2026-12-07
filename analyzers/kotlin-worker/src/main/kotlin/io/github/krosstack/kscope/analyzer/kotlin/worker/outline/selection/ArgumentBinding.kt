package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.spi.worker.ScriptArgument

internal data class ParameterSlot(val name: String?, val optional: Boolean, val vararg: Boolean) {
    val isRequired: Boolean get() = !optional && !vararg
}

internal class ArgumentBinding(private val parameters: List<ParameterSlot>) {
    private val bound = linkedMapOf<Int, List<ScriptArgument>>()
    private var position = 0
    private var positionalAllowed = true

    fun bind(arguments: List<ScriptArgument>, spreads: List<Boolean>): MutableMap<Int, List<ScriptArgument>>? =
        bound.takeIf { arguments.indices.all { index -> add(arguments[index], spreads.getOrNull(index) == true) } }

    private fun add(argument: ScriptArgument, spread: Boolean): Boolean {
        val index = if (argument.name == null) position else parameters.indexOfFirst { it.name == argument.name }
        val parameter = parameters.getOrNull(index) ?: return false
        val accepted = canBind(index, argument, spread)
        if (accepted) {
            bound[index] = bound[index].orEmpty() + argument
            if (argument.name != null && index != position) positionalAllowed = false
            if (index == position && (!parameter.vararg || argument.name != null)) position++
        }
        return accepted
    }

    private fun canBind(index: Int, argument: ScriptArgument, spread: Boolean): Boolean {
        val parameter = parameters[index]
        val duplicate = index in bound && (argument.name != null || !parameter.vararg)
        val invalidPosition = argument.name == null && !positionalAllowed
        val invalidSpread = spread && !parameter.vararg
        return !duplicate && !invalidPosition && !invalidSpread
    }
}
