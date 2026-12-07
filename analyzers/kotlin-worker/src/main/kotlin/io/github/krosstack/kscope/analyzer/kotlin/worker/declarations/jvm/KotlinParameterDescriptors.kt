package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.components.KaDiagnosticCheckerFilter
import org.jetbrains.kotlin.analysis.api.diagnostics.KaSeverity
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

internal object KotlinParameterDescriptors {
    fun of(function: KtNamedFunction): List<String?>? {
        if (function.hasModifier(KtTokens.SUSPEND_KEYWORD)) return null
        return analyze(function) {
            val symbol = function.symbol
            if (symbol.contextReceivers.isNotEmpty() || hasTypeErrors(function)) return@analyze null
            val receiver = listOfNotNull(symbol.receiverParameter?.returnType)
            val parameters = symbol.valueParameters.map { if (it.isVararg) it.varargArrayType else it.returnType }
            (receiver + parameters).map { descriptorOf(it) }
        }
    }

    private fun KaSession.hasTypeErrors(function: KtNamedFunction): Boolean {
        val file = function.containingKtFile
        val types = function.valueParameters.mapNotNull { it.typeReference } +
            listOfNotNull(function.receiverTypeReference)
        val ranges = (file.importDirectives + types).map { it.textRange }
        return file.collectDiagnostics(KaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS).any { diagnostic ->
            diagnostic.severity == KaSeverity.ERROR && ranges.any { it.contains(diagnostic.psi.textRange) }
        }
    }

    private fun KaSession.descriptorOf(type: KaType?): String? {
        if (type !is KaClassType) return null
        val element = type.arrayElementType
        return if (element != null && descriptorOf(element) == null) null else type.mapToJvmType().descriptor
    }
}
