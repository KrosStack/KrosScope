package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction

internal class PluginEntryPoint(private val symbols: SourceSymbols) {
    fun find(declaration: KtClass): KtNamedFunction? {
        val functions = declaration.declarations.filterIsInstance<KtNamedFunction>().filter { it.name == "apply" }
        val overrides = functions.filter { it.hasModifier(KtTokens.OVERRIDE_KEYWORD) }
        val candidates = if (overrides.isEmpty()) listOfNotNull(functions.singleOrNull()) else overrides
        val target = declaration.superTypeListEntries.mapNotNull { it.typeReference }.filter(symbols::isPlugin)
            .singleOrNull()?.userType() ?: return null
        val identity = symbols.typeIdentity(target.typeArguments.single().typeReference)
        return candidates.singleOrNull {
            hasEntryShape(it) && identity != null &&
                symbols.typeIdentity(it.namedParameters().single().typeReference) == identity
        }
    }

    private fun hasEntryShape(function: KtNamedFunction): Boolean =
        function.namedParameters().size == 1 && !function.namedParameters().single().isVarArg &&
            function.receiverTypeReference == null && function.typeParameters.isEmpty()
}
