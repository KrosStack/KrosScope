package io.github.krosstack.kscope.detekt

import org.jetbrains.kotlin.KtNodeTypes
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.ValueArgument

private val literalTypes = setOf(
    "String",
    "Boolean",
    "Char",
    "Int",
    "Long",
    "Short",
    "Byte",
    "UInt",
    "ULong",
    "UShort",
    "UByte",
    "Float",
    "Double",
)

internal fun ValueArgument.applicabilityTo(parameter: KtParameter): ArgumentApplicability {
    val expression = getArgumentExpression()
    val type = parameter.typeReference?.typeElement
    val declared = parameter.typeReference?.text?.removeSuffix("?")
    return when {
        parameter.isVarArg && isNamed() -> ArgumentApplicability.Unknown
        expression is KtLambdaExpression -> expression.lambdaApplicability(parameter)
        declared !in literalTypes || parameter.hasUnresolvedLiteralType(declared) -> ArgumentApplicability.Unknown
        expression?.text == "null" -> acceptance(type is KtNullableType)
        else -> expression.literalApplicability(declared)
    }
}

private fun KtExpression?.literalApplicability(declared: String?): ArgumentApplicability = when (this) {
    is KtStringTemplateExpression -> acceptance(declared == "String")
    is KtConstantExpression -> constantApplicability(declared)
    else -> ArgumentApplicability.Unknown
}

private fun KtConstantExpression.constantApplicability(declared: String?): ArgumentApplicability =
    when (node.elementType) {
        KtNodeTypes.INTEGER_CONSTANT -> integerApplicability(text, declared)
        KtNodeTypes.FLOAT_CONSTANT -> floatingApplicability(declared)
        KtNodeTypes.BOOLEAN_CONSTANT -> acceptance(declared == "Boolean")
        KtNodeTypes.CHARACTER_CONSTANT -> acceptance(declared == "Char")
        else -> ArgumentApplicability.Unknown
    }

private fun KtConstantExpression.floatingApplicability(declared: String?): ArgumentApplicability {
    val literalType = if (text.endsWith("f", ignoreCase = true)) "Float" else "Double"
    return acceptance(declared == literalType)
}

internal fun acceptance(accepts: Boolean): ArgumentApplicability =
    if (accepts) ArgumentApplicability.Accepts else ArgumentApplicability.Rejects
