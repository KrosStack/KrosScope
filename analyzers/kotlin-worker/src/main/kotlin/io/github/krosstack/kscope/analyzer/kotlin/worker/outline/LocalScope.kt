package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDestructuringDeclaration
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtForExpression
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtFunctionLiteral
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtWhenExpression

internal fun localValue(expression: KtNameReferenceExpression): KtNamedDeclaration? =
    visibleDeclarations(expression).firstOrNull { it !is KtNamedFunction && it !is KtClassOrObject }

internal fun visibleDeclarations(
    expression: KtNameReferenceExpression,
    name: String = expression.getReferencedName(),
): Sequence<KtNamedDeclaration> = generateSequence(expression.parent) { it.parent }.flatMap { scope ->
    scopedDeclarations(scope, expression).asSequence()
}.filter { it.name == name || (name == "it" && it is KtFunctionLiteral) }

private fun scopedDeclarations(scope: PsiElement, expression: KtExpression): List<KtNamedDeclaration> = when (scope) {
    is KtBlockExpression ->
        scope.statements.takeWhile { it.textOffset < expression.textOffset }
            .filterNot { initializes(it, expression) }.asReversed().flatMap(::declaredNames)

    is KtFunction -> scope.valueParameters.flatMap(::parameterNames) +
        listOfNotNull((scope as? KtFunctionLiteral)?.takeIf { implicitParameter(it, expression) })

    is KtForExpression -> if (scope.body.encloses(expression)) {
        listOfNotNull(scope.loopParameter).flatMap(::parameterNames) + scope.destructuringDeclaration?.entries.orEmpty()
    } else {
        emptyList()
    }

    is KtCatchClause -> listOfNotNull(scope.catchParameter).takeIf { scope.catchBody.encloses(expression) }.orEmpty()

    is KtWhenExpression -> listOfNotNull(scope.subjectVariable).takeIf {
        scope.entries.any { entry -> entry.textRange.contains(expression.textRange) }
    }.orEmpty()

    else -> emptyList()
}

private fun declaredNames(statement: KtExpression): List<KtNamedDeclaration> = when (statement) {
    is KtDestructuringDeclaration -> statement.entries
    is KtProperty -> listOf(statement)
    is KtNamedFunction -> listOf(statement)
    is KtClassOrObject -> listOf(statement)
    else -> emptyList()
}

private fun initializes(statement: KtExpression, expression: KtExpression): Boolean =
    (statement is KtProperty || statement is KtDestructuringDeclaration) && statement.encloses(expression)

private fun parameterNames(parameter: KtParameter): List<KtNamedDeclaration> =
    parameter.destructuringDeclaration?.entries ?: listOf(parameter)

private fun PsiElement?.encloses(expression: KtExpression): Boolean = this?.textRange?.contains(
    expression.textRange,
) == true

private fun implicitParameter(function: KtFunctionLiteral, expression: KtExpression): Boolean =
    expression.text == "it" && !function.hasParameterSpecification()
