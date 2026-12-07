package io.github.krosstack.kscope.detekt

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtFunctionType
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtParameter

internal fun KtLambdaExpression.lambdaApplicability(parameter: KtParameter): ArgumentApplicability {
    val reference = parameter.typeReference
    val type = reference?.typeElement as? KtFunctionType
    if (reference == null || type == null || reference.hasModifier(KtTokens.SUSPEND_KEYWORD)) {
        return ArgumentApplicability.Unknown
    }
    val compatible = reference.annotationEntries.isEmpty() && type.hasPlainSyntax() &&
        hasCompatibleParameters(type.parameters.size)
    return if (compatible) ArgumentApplicability.Accepts else ArgumentApplicability.Unknown
}

private fun KtFunctionType.hasPlainSyntax(): Boolean = receiverTypeReference == null && contextParameterList == null &&
    returnTypeReference != null && parameters.all { it.typeReference != null }

private fun KtLambdaExpression.hasCompatibleParameters(count: Int): Boolean = when {
    valueParameters.any { it.destructuringDeclaration != null } -> false
    functionLiteral.hasParameterSpecification() -> valueParameters.size == count
    else -> count <= 1
}
