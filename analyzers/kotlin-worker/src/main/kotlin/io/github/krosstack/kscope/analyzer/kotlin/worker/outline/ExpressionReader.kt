package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control.ControlFlow
import io.github.krosstack.kscope.analyzer.kotlin.worker.syntax.literalValue
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtEscapeStringTemplateEntry
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

internal class ExpressionReader(private val lines: LineIndex) {
    fun argument(name: String?, expression: KtExpression): ScriptArgument =
        ScriptArgument(name, literalValue(expression), expression.text, read(expression))

    fun read(expression: KtExpression?): ScriptExpression {
        val literal = literalValue(expression)
        if (literal != null) return ScriptExpression.Literal(literal, kindOf(expression))
        return when (expression) {
            is KtParenthesizedExpression -> read(expression.expression)
            is KtNameReferenceExpression -> ScriptExpression.Access(expression.getReferencedName())
            is KtDotQualifiedExpression -> qualified(expression)
            is KtCallExpression -> call(expression, null)
            is KtBinaryExpression -> entry(expression)
            is KtStringTemplateExpression -> template(expression)
            else -> ScriptExpression.Unknown
        }
    }

    private fun kindOf(expression: KtExpression?): ScriptLiteralKind = when {
        expression is KtParenthesizedExpression -> kindOf(expression.expression)
        expression is KtStringTemplateExpression -> ScriptLiteralKind.STRING
        literalValue(expression) in setOf("true", "false") -> ScriptLiteralKind.BOOLEAN
        else -> ScriptLiteralKind.NUMBER
    }

    private fun qualified(expression: KtDotQualifiedExpression): ScriptExpression {
        val receiver = read(expression.receiverExpression)
        return when (val selector = expression.selectorExpression) {
            is KtNameReferenceExpression -> ScriptExpression.Access(selector.getReferencedName(), receiver)
            is KtCallExpression -> call(selector, receiver)
            else -> ScriptExpression.Unknown
        }
    }

    private fun call(expression: KtCallExpression, receiver: ScriptExpression?): ScriptExpression {
        val reader = CallReader(lines) {
            OutlineReader(lines, controlFlow = ControlFlow.MARK).readStatements(it, nested = true)
        }
        val call = reader.callOf(expression, expression) ?: return ScriptExpression.Unknown
        return ScriptExpression.Call(call, receiver)
    }

    private fun entry(expression: KtBinaryExpression): ScriptExpression =
        if (expression.operationReference.text == "to") {
            ScriptExpression.Entry(read(expression.left), read(expression.right))
        } else {
            ScriptExpression.Unknown
        }

    private fun template(expression: KtStringTemplateExpression): ScriptExpression = ScriptExpression.Template(
        expression.entries.map { entry ->
            when {
                entry.expression != null -> read(entry.expression)
                entry is KtEscapeStringTemplateEntry -> ScriptExpression.Literal(entry.unescapedValue)
                else -> ScriptExpression.Literal(entry.text)
            }
        },
    )
}
