package io.github.krosstack.kscope.analyzer.gradle.groovy

import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind
import org.codehaus.groovy.ast.expr.ConstantExpression
import org.codehaus.groovy.ast.expr.ConstructorCallExpression
import org.codehaus.groovy.ast.expr.Expression
import org.codehaus.groovy.ast.expr.GStringExpression
import org.codehaus.groovy.ast.expr.ListExpression
import org.codehaus.groovy.ast.expr.MapExpression
import org.codehaus.groovy.ast.expr.MethodCallExpression
import org.codehaus.groovy.ast.expr.PropertyExpression
import org.codehaus.groovy.ast.expr.TupleExpression
import org.codehaus.groovy.ast.expr.VariableExpression

internal class GroovyExpressions(private val source: SourceText) {
    fun read(expression: Expression): ScriptExpression {
        val literal = literalValue(expression)
        if (literal != null) return ScriptExpression.Literal(literal, kindOf(expression))
        return when (expression) {
            is VariableExpression -> ScriptExpression.Access(expression.name)
            is PropertyExpression -> property(expression)
            is MethodCallExpression -> call(expression)
            is ConstructorCallExpression -> constructor(expression)
            is ListExpression -> ScriptExpression.Sequence(expression.expressions.map(::read))
            is MapExpression -> ScriptExpression.Mapping(GroovyArguments(source).entriesOf(expression))
            is GStringExpression -> template(expression)
            else -> ScriptExpression.Unknown
        }
    }

    private fun kindOf(expression: Expression): ScriptLiteralKind = when ((expression as? ConstantExpression)?.value) {
        is String -> ScriptLiteralKind.STRING
        is Boolean -> ScriptLiteralKind.BOOLEAN
        else -> ScriptLiteralKind.NUMBER
    }

    private fun property(expression: PropertyExpression): ScriptExpression {
        val name = expression.propertyAsString
        return if (name == null || expression.isSafe || expression.isSpreadSafe) {
            ScriptExpression.Unknown
        } else {
            ScriptExpression.Access(name, read(expression.objectExpression))
        }
    }

    private fun call(expression: MethodCallExpression): ScriptExpression {
        if (expression.isSafe || expression.isSpreadSafe) return ScriptExpression.Unknown
        val call = GroovyStatements(source).callOf(expression)
        val receiver = if (expression.isImplicitThis) null else read(expression.objectExpression)
        return if (call == null) ScriptExpression.Unknown else ScriptExpression.Call(call, receiver)
    }

    private fun constructor(expression: ConstructorCallExpression): ScriptExpression {
        val range = source.range(expression) ?: return ScriptExpression.Unknown
        val arguments = expression.arguments as? TupleExpression
        val reader = GroovyArguments(source)
        val call = ScriptCall(
            name = expression.type.name,
            receiver = null,
            arguments = arguments?.expressions.orEmpty().map { reader.argument(null, it) },
            body = emptyList(),
            assignments = emptyMap(),
            range = range,
        )
        return ScriptExpression.Call(call)
    }

    private fun template(expression: GStringExpression): ScriptExpression {
        val parts = expression.strings.flatMapIndexed { index, string ->
            listOfNotNull(read(string), expression.values.getOrNull(index)?.let(::read))
        }
        return ScriptExpression.Template(parts)
    }
}
