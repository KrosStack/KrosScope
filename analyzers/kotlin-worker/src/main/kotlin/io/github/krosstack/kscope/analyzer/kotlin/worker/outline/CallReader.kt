package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.analyzer.kotlin.worker.syntax.literalValue
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/** Reads call-shaped statements: plain, qualified, infix, bare names and delegated properties. */
internal class CallReader(private val lines: LineIndex, private val readLambdaBody: (List<KtExpression>) -> Body) {
    /** [statement] is the whole statement; it gives the range, while [expression] is the part being read. */
    fun callOf(expression: KtExpression, statement: KtExpression): ScriptCall? = when (expression) {
        is KtParenthesizedExpression -> expression.expression?.let { callOf(it, statement) }
        is KtBinaryExpression -> infixCall(expression, statement)
        is KtQualifiedExpression -> qualifiedCall(expression, statement)
        is KtCallExpression -> plainCall(expression, null, statement)
        is KtNameReferenceExpression -> bareName(expression, statement)
        else -> null
    }

    fun delegatedCall(property: KtProperty): ScriptCall? {
        val call = property.delegateExpression?.let { callOf(it, property) }
        return property.name?.let { name -> call?.withLeadingLiteral(name) }
    }

    private fun ScriptCall.withLeadingLiteral(value: String) =
        copy(arguments = listOf(ScriptArgument(null, value, value)) + arguments)

    private fun infixCall(expression: KtBinaryExpression, statement: KtExpression): ScriptCall? {
        val chain = infixChain(expression)
        val call = chain.lastOrNull()?.left?.let { callOf(it, statement) } ?: return null
        val modifiers = chain.asReversed().mapNotNull { operation ->
            operation.right?.let { operation.operationReference.text to it.text }
        }
        return call.copy(assignments = modifiers.toMap() + call.assignments)
    }

    private fun qualifiedCall(expression: KtQualifiedExpression, statement: KtExpression): ScriptCall? =
        (expression.selectorExpression as? KtCallExpression)
            ?.let { plainCall(it, expression.receiverExpression.text, statement) }

    private fun bareName(expression: KtNameReferenceExpression, statement: KtExpression) =
        ScriptCall(expression.getReferencedName(), null, emptyList(), emptyList(), emptyMap(), rangeOf(statement))

    private fun plainCall(call: KtCallExpression, receiver: String?, statement: KtExpression): ScriptCall? {
        val name = calleeName(call) ?: return null
        val lambdas = lambdaArguments(call)
        val body = readLambdaBody(lambdas.flatMap { it.bodyExpression?.statements.orEmpty() })
        val arguments = call.valueArguments.filterNot { it.getArgumentExpression() is KtLambdaExpression }
            .mapNotNull { argument ->
                argument.getArgumentExpression()?.let { argumentOf(argument.getArgumentName()?.asName?.asString(), it) }
            }
        val typeArguments = call.typeArguments.mapNotNull { it.typeReference?.text }
        return ScriptCall(
            name,
            receiver,
            arguments,
            body.calls,
            body.assignments,
            rangeOf(statement),
            typeArguments,
            assignedValues = body.assignedValues,
            hasLambda = lambdas.isNotEmpty(),
        )
    }

    private fun calleeName(call: KtCallExpression): String? = when (val callee = call.calleeExpression) {
        is KtNameReferenceExpression -> callee.getReferencedName()
        is KtStringTemplateExpression -> literalValue(callee)
        else -> null
    }

    private fun argumentOf(name: String?, expression: KtExpression) = ExpressionReader(lines).argument(name, expression)

    private fun rangeOf(statement: KtExpression) =
        lines.range(statement.textRange.startOffset, statement.textRange.endOffset)
}

private fun lambdaArguments(call: KtCallExpression): List<KtLambdaExpression> = (
    call.valueArguments.mapNotNull { it.getArgumentExpression() as? KtLambdaExpression } +
        call.lambdaArguments.mapNotNull { it.getLambdaExpression() }
    ).distinct()

/** The number of lambdas that the call a statement consists of is given as arguments. */
internal fun lambdaCountOf(statement: KtExpression): Int = when (statement) {
    is KtParenthesizedExpression -> statement.expression?.let(::lambdaCountOf) ?: 0
    is KtQualifiedExpression -> (statement.selectorExpression as? KtCallExpression)?.let(::lambdaCountOf) ?: 0
    is KtCallExpression -> lambdaArguments(statement).size
    is KtBinaryExpression -> infixChain(statement).lastOrNull()?.left?.let(::lambdaCountOf) ?: 0
    else -> 0
}

private fun infixChain(expression: KtBinaryExpression): List<KtBinaryExpression> =
    generateSequence(expression) { it.left as? KtBinaryExpression }
        .takeWhile { it.operationToken == KtTokens.IDENTIFIER }.toList()
