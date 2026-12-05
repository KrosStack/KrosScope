package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLabeledExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtThisExpression
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

internal enum class HelperReceiver { IMPLICIT, SELF, OTHER }

internal fun sourceCall(statement: KtExpression): KtCallExpression? = when (statement) {
    is KtParenthesizedExpression -> statement.expression?.let(::sourceCall)
    is KtBinaryExpression -> statement.left?.let(::sourceCall)
    is KtQualifiedExpression -> statement.selectorExpression as? KtCallExpression
    is KtCallExpression -> statement
    else -> null
}

internal fun receiverExpression(statement: KtExpression): KtExpression? = when (statement) {
    is KtParenthesizedExpression -> statement.expression?.let(::receiverExpression)
    is KtBinaryExpression -> statement.left?.let(::receiverExpression)
    is KtQualifiedExpression -> statement.receiverExpression
    else -> null
}

internal fun helperReceiver(statement: KtExpression, scope: ReadScope): HelperReceiver = when (statement) {
    is KtParenthesizedExpression -> statement.expression?.let { helperReceiver(it, scope) }
        ?: HelperReceiver.OTHER

    is KtBinaryExpression -> statement.left?.let { helperReceiver(it, scope) } ?: HelperReceiver.OTHER

    is KtQualifiedExpression ->
        if (isSelf(statement.receiverExpression, emptySet(), scope)) HelperReceiver.SELF else HelperReceiver.OTHER

    else -> HelperReceiver.IMPLICIT
}

private fun isSelf(expression: KtExpression, seen: Set<KtProperty>, scope: ReadScope): Boolean = when (expression) {
    is KtThisExpression -> isOwnerThis(expression, scope)

    is KtParenthesizedExpression -> expression.expression?.let { isSelf(it, seen, scope) } == true

    is KtNameReferenceExpression -> {
        val local = localValue(expression) as? KtProperty
        local != null && !local.isVar && local !in seen &&
            local.initializer?.let { isSelf(it, seen + local, scope) } == true
    }

    else -> false
}

internal fun isOwnerThis(expression: KtThisExpression, scope: ReadScope): Boolean {
    val label = expression.getLabelName()
    val function = scope.stack.lastOrNull()
    val nested = generateSequence(expression.parent) { it.parent }
        .takeWhile { it != function }.any { it is KtLambdaExpression }
    return scope.owner != null && (
        (label != null && labelledOwner(expression) == scope.owner) ||
            (label == null && function?.receiverTypeReference == null && !nested)
        )
}

internal fun labelledOwner(expression: KtThisExpression): KtNamedDeclaration? {
    val label = expression.getLabelName() ?: return null
    return generateSequence(expression.parent) { it.parent }.firstOrNull {
        when (it) {
            is KtClassOrObject -> it.name == label
            is KtNamedFunction -> it.name == label
            is KtLabeledExpression -> it.getLabelName() == label
            is KtLambdaExpression -> it.getStrictParentOfType<KtCallExpression>()?.calleeExpression?.text == label
            else -> false
        }
    } as? KtNamedDeclaration
}
