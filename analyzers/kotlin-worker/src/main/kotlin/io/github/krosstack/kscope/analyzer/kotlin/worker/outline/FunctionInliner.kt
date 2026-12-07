package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.syntax.literalValue
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

private const val MAX_DEPTH = 2
private const val THIS = "this"

/**
 * Replaces a call of a function of the same source set by the body of that function, as `apply` of a plugin would
 * run it. Everything inlined is placed at the range of the call, since the ranges of another file mean nothing in
 * this one. A function that is not inlined is remembered in [notInlined].
 */
internal class FunctionInliner(private val index: FunctionIndex) {
    private val skipped = sortedSetOf<String>()

    val notInlined: List<String> get() = skipped.toList()

    fun inline(call: ScriptCall, scope: ReadScope, lambdas: Int, statement: KtExpression): ScriptCall {
        val resolution = index.resolve(call, scope, statement)
        return when (resolution) {
            HelperResolution.External -> call
            HelperResolution.Unknown -> notFollowed(call)
            is HelperResolution.Selected -> followed(call, resolution.target, scope, lambdas)
        }
    }

    private fun followed(call: ScriptCall, target: HelperTarget, scope: ReadScope, lambdas: Int): ScriptCall {
        val refused = lambdas > 0 || scope.depth >= MAX_DEPTH || target.function in scope.stack
        if (call.givesLambda()) skipped += call.name
        return if (refused) notFollowed(call) else call.copy(body = inlinedBody(call, target, scope), inlined = true)
    }

    private fun notFollowed(call: ScriptCall): ScriptCall {
        skipped += call.name
        return call
    }

    private fun ScriptCall.givesLambda(): Boolean = hasLambda || body.isNotEmpty() || assignments.isNotEmpty()

    private fun inlinedBody(call: ScriptCall, target: HelperTarget, scope: ReadScope): List<ScriptCall> {
        val function = target.function
        val inner = ReadScope(
            scope.depth + 1,
            scope.stack + function,
            setOf(THIS),
            function.containingClassOrObject,
        )
        val file = function.containingKtFile
        val reader = OutlineReader(index.lines(file), SourceForms(index.lines(file), this, inner))
        val statements = function.bodyBlockExpression?.statements ?: listOfNotNull(function.bodyExpression)
        val body = bindings(call, target) + reader.readStatements(statements, nested = false).calls
        val types = function.typeParameters.mapNotNull { it.name }.zip(call.typeArguments).toMap()
        return body.map { it.withTypes(types).placedAt(call.range) }
    }

    private fun bindings(call: ScriptCall, target: HelperTarget): List<ScriptCall> {
        val function = target.function
        val receiver = function.receiverTypeReference?.let {
            valueBinding(THIS, it.text, call.receiver?.let { text -> ScriptArgument(null, null, text) }, call.range)
        }
        val parameters = function.namedParameters().mapIndexed { index, parameter ->
            val arguments = target.arguments[index].orEmpty()
            val default = target.defaultValues[index]?.takeUnless { parameter.isVarArg }?.let(::defaultValue)
            val value = arguments.firstOrNull() ?: default
            valueBinding(parameter.name.orEmpty(), parameter.typeReference?.text, value, call.range)
                .let {
                    it.copy(
                        arguments = it.arguments + arguments.drop(1).map { argument -> argument.copy(name = null) },
                    )
                }
        }
        return listOfNotNull(receiver) + parameters
    }

    private fun defaultValue(parameter: KtParameter): ScriptArgument? {
        val expression = parameter.defaultValue?.takeIf { literalValue(it) != null || it.text == "null" }
        return expression?.let { ExpressionReader(index.lines(parameter.containingKtFile)).argument(null, it) }
    }
}
