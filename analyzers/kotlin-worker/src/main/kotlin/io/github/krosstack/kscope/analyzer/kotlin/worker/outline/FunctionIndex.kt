package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.CallBinding
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.CallableDeclarations
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.HelperCandidates
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.mayBeOperator
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtThisExpression
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

internal fun KtNamedFunction.namedParameters(): List<KtParameter> = valueParameters.filter { it.name != null }

internal data class HelperTarget(
    val function: KtNamedFunction,
    val arguments: Map<Int, List<ScriptArgument>>,
    val defaultValues: Map<Int, KtParameter?>,
)

internal sealed interface HelperResolution {
    data class Selected(val target: HelperTarget) : HelperResolution
    data object Unknown : HelperResolution
    data object External : HelperResolution
}

internal class FunctionIndex(files: List<KtFile>) {
    val symbols = SourceSymbols(files)
    private val inheritance = HelperInheritance(symbols)
    private val candidates = HelperCandidates(symbols, inheritance)
    private val receivers = ReceiverTypes(symbols)
    private val reach = HelperReach(symbols, inheritance, receivers, candidates)
    private val entries = symbols.declarationsByName.values.flatten().filterIsInstance<KtNamedFunction>()
        .mapNotNull { it.containingClassOrObject as? KtClass }.distinct()
        .mapNotNull { PluginEntryPoint(symbols).find(it) }.toSet()
    private val lineIndexes = files.associateWith { LineIndex(it.text) }

    fun lines(file: KtFile): LineIndex = lineIndexes.getValue(file)

    fun resolve(call: ScriptCall, scope: ReadScope, statement: KtExpression): HelperResolution {
        val binding = CallBinding(call, statement, lines(statement.containingKtFile))
        return when {
            !allowsReceiver(statement, scope) -> qualified(call, scope, binding, statement)
            candidates.unresolvedImport(call.name, scope) -> HelperResolution.Unknown
            else -> helper(call, scope, binding, statement)
        }
    }

    private fun helper(
        call: ScriptCall,
        scope: ReadScope,
        binding: CallBinding,
        statement: KtExpression,
    ): HelperResolution {
        val named = candidates.named(call.name, statement, scope).filterNot { it in entries }
        val invokes = candidates.named("invoke", statement, scope).filterIsInstance<KtNamedFunction>()
            .filter { it.receiverTypeReference != null && mayBeOperator(it) }
        val callables = CallableDeclarations(symbols, inheritance, invokes) { candidates.accessible(it, scope) }
        val remaining = named.filter { callables.accepts(it, binding) }
        val function = (remaining.singleOrNull() as? KtNamedFunction)?.takeIf {
            followable(it, call.name, scope) && !candidates.externalImport(call.name, scope) &&
                reach.reaches(it, call.name, statement, scope)
        }
        return when {
            remaining.isEmpty() -> HelperResolution.External
            function == null -> HelperResolution.Unknown
            else -> selected(function, binding)
        }
    }

    private fun selected(function: KtNamedFunction, binding: CallBinding): HelperResolution {
        val defaults = inheritance.defaults(function)
        val arguments = binding.bind(function, defaults.keys) ?: return HelperResolution.Unknown
        val omitted = defaults.filterKeys { it !in arguments }
        return HelperResolution.Selected(HelperTarget(function, arguments, omitted))
    }

    private fun followable(function: KtNamedFunction, name: String, scope: ReadScope): Boolean =
        function.bodyExpression != null && function in symbols.declarationsByName[function.name].orEmpty() &&
            !candidates.opaque(name, function, scope)

    private fun qualified(
        call: ScriptCall,
        scope: ReadScope,
        binding: CallBinding,
        statement: KtExpression,
    ): HelperResolution {
        val explicit = receivers.owners(receiverExpression(statement), scope)
        val owners = receivers.lexicalOwners(scope) + explicit
        val available = owners.flatMap { inheritance.named(it, call.name) }.toSet()
        val declared = symbols.declarationsByName[call.name].orEmpty().filterIsInstance<KtNamedFunction>()
            .filter { candidates.accessible(it, scope) }
            .filter { binding.bind(it, inheritance.defaults(it).keys) != null }
            .filter { it.containingClassOrObject == null || it in available }
            .filterNot { it in entries && it.containingClassOrObject !in explicit }
        val imported = candidates.imported(call.name, scope).isNotEmpty()
        return if (declared.isNotEmpty() || imported) HelperResolution.Unknown else HelperResolution.External
    }
}

private fun allowsReceiver(statement: KtExpression, scope: ReadScope): Boolean {
    val receiver = generateSequence(receiverExpression(statement)) {
        (it as? KtParenthesizedExpression)?.expression
    }.lastOrNull()
    return receiver == null || receiver is KtThisExpression ||
        (receiver is KtNameReferenceExpression && receiver.getReferencedName() == "it") ||
        helperReceiver(statement, scope) == HelperReceiver.SELF
}
