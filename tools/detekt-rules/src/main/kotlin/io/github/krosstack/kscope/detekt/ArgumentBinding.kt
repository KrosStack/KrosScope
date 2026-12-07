package io.github.krosstack.kscope.detekt

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.ValueArgument

/**
 * Binds positional and named arguments, vararg elements, a final trailing lambda and defaults without type resolution.
 * Unknown shapes are spread arguments, generic or extension members, members with context receivers or parameters,
 * explicit call type arguments, multiple trailing lambdas, a trailing lambda targeting a vararg, named vararg arrays,
 * incomplete argument or parameter syntax, non-lambda values for function parameters, non-literal expressions
 * and unresolved declared types. Lambda binding is unknown for incompatible or implicit multi-parameter arity,
 * destructuring, aliases, nullable, suspend, receiver, contextual or annotated function types, functional interfaces,
 * generic or literal parameter types, callable references and anonymous functions. Suspend members and literal types
 * with enclosing type parameters, declared type names or imports that may shadow their names are also unknown.
 */
internal class ArgumentBinding(private val member: KtNamedFunction) {
    private val parameters = member.valueParameters

    fun bind(call: KtCallExpression): ArgumentApplicability {
        if (hasUnknownShape(call)) return ArgumentApplicability.Unknown
        val supplied = mutableMapOf<KtParameter, ValueArgument>()
        val results = call.valueArguments.mapIndexed { index, argument ->
            val parameter = parameterFor(call, argument, index)
            when {
                parameter == null -> ArgumentApplicability.Rejects

                isDuplicate(parameter, argument, supplied[parameter]) -> ArgumentApplicability.Rejects

                else -> {
                    supplied[parameter] = argument
                    argument.applicabilityTo(parameter)
                }
            }
        }
        return bindingApplicability(supplied.keys, results)
    }

    private fun bindingApplicability(
        supplied: Set<KtParameter>,
        results: List<ArgumentApplicability>,
    ): ArgumentApplicability {
        val missingRequired = parameters.any { !it.hasDefaultValue() && !it.isVarArg && it !in supplied }
        return when {
            missingRequired || ArgumentApplicability.Rejects in results -> ArgumentApplicability.Rejects
            ArgumentApplicability.Unknown in results -> ArgumentApplicability.Unknown
            else -> ArgumentApplicability.Accepts
        }
    }

    private fun hasUnknownShape(call: KtCallExpression): Boolean =
        hasUnknownSignature() || call.typeArguments.isNotEmpty() || call.lambdaArguments.size > 1 ||
            call.valueArguments.any { it.isSpread || it.getArgumentExpression() == null } ||
            parameters.any { it.typeReference == null } ||
            (call.lambdaArguments.isNotEmpty() && parameters.lastOrNull()?.isVarArg == true)

    private fun hasUnknownSignature(): Boolean = member.hasModifier(KtTokens.SUSPEND_KEYWORD) ||
        member.typeParameters.isNotEmpty() || member.receiverTypeReference != null ||
        member.contextParameters.isNotEmpty() || member.contextReceivers.isNotEmpty()

    private fun parameterFor(call: KtCallExpression, argument: ValueArgument, index: Int): KtParameter? {
        val name = argument.getArgumentName()?.asName?.asString()
        return when {
            argument is KtLambdaArgument -> parameters.lastOrNull()
            name != null -> parameters.firstOrNull { it.name == name }
            else -> positionalParameter(call, index)
        }
    }

    private fun positionalParameter(call: KtCallExpression, index: Int): KtParameter? {
        val varargIndex = parameters.indexOfFirst { it.isVarArg }
        return when {
            followsReorderedNames(call, index) -> null

            varargIndex in 0..index -> {
                val namedBefore = call.valueArguments.subList(varargIndex, index).any { it.isNamed() }
                parameters[varargIndex].takeUnless { namedBefore }
            }

            else -> parameters.getOrNull(index)
        }
    }

    private fun followsReorderedNames(call: KtCallExpression, index: Int): Boolean =
        call.valueArguments.take(index).withIndex().any { (position, argument) ->
            val name = argument.getArgumentName()?.asName?.asString()
            name != null && name != parameters.getOrNull(position)?.name
        }

    private fun isDuplicate(parameter: KtParameter, argument: ValueArgument, previous: ValueArgument?): Boolean =
        previous != null && (!parameter.isVarArg || argument.isNamed() || previous.isNamed())
}
