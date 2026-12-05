package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control

import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDoWhileExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtForExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtLabeledExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtLoopExpression
import org.jetbrains.kotlin.psi.KtReturnExpression
import org.jetbrains.kotlin.psi.KtThrowExpression
import org.jetbrains.kotlin.psi.KtTryExpression
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.kotlin.psi.KtWhileExpression
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

internal enum class ControlFlow {
    FLATTEN,
    ANNOUNCE,
    MARK,
}

/** The branches of a conditional, a `try` or a loop; null for any other expression. */
internal fun controlBranches(statement: KtExpression): List<KtExpression>? = when (statement) {
    is KtIfExpression -> listOfNotNull(statement.then, statement.`else`)

    is KtWhenExpression -> statement.entries.mapNotNull { it.expression }

    is KtTryExpression -> listOfNotNull(statement.tryBlock, statement.finallyBlock?.finalExpression) +
        statement.catchClauses.mapNotNull { it.catchBody }

    is KtLoopExpression -> listOfNotNull(statement.body)

    else -> null
}

/**
 * The keyword of a statement that leaves its body: `return` for a return from the innermost lambda, `leave` for a
 * labeled return from an enclosing one, `throw`; null for any other expression.
 */
internal fun exitKeyword(statement: KtExpression): String? = when (statement) {
    is KtReturnExpression -> if (returnsFromInnermostLambda(statement)) "return" else "leave"
    is KtThrowExpression -> "throw"
    else -> null
}

private fun returnsFromInnermostLambda(statement: KtReturnExpression): Boolean {
    val label = statement.getLabelName()
    val lambda = statement.getParentOfType<KtLambdaExpression>(strict = true)
    return label == null || lambda == null || label == labelOf(lambda)
}

private fun labelOf(lambda: KtLambdaExpression): String? = (lambda.parent as? KtLabeledExpression)?.getLabelName()
    ?: lambda.getParentOfType<KtCallExpression>(strict = true)?.calleeExpression?.text

/** The keyword that opens a conditional, a `try` or a loop. */
internal fun controlKeyword(statement: KtExpression): String = when (statement) {
    is KtIfExpression -> "if"
    is KtWhenExpression -> "when"
    is KtTryExpression -> "try"
    is KtForExpression -> "for"
    is KtWhileExpression -> "while"
    is KtDoWhileExpression -> "do"
    else -> statement.text
}
