package io.github.krosstack.kscope.analyzer.gradle.groovy

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptAssignment
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.codehaus.groovy.ast.expr.BinaryExpression
import org.codehaus.groovy.ast.expr.DeclarationExpression
import org.codehaus.groovy.ast.expr.Expression
import org.codehaus.groovy.ast.expr.MethodCallExpression
import org.codehaus.groovy.ast.expr.TupleExpression
import org.codehaus.groovy.ast.expr.VariableExpression
import org.codehaus.groovy.ast.stmt.BlockStatement
import org.codehaus.groovy.ast.stmt.DoWhileStatement
import org.codehaus.groovy.ast.stmt.EmptyStatement
import org.codehaus.groovy.ast.stmt.ExpressionStatement
import org.codehaus.groovy.ast.stmt.ForStatement
import org.codehaus.groovy.ast.stmt.IfStatement
import org.codehaus.groovy.ast.stmt.LoopingStatement
import org.codehaus.groovy.ast.stmt.ReturnStatement
import org.codehaus.groovy.ast.stmt.Statement
import org.codehaus.groovy.ast.stmt.SwitchStatement
import org.codehaus.groovy.ast.stmt.ThrowStatement
import org.codehaus.groovy.ast.stmt.TryCatchStatement

/** The calls of a list of statements and the plain assignments among them. */
internal class OutlineBody(
    val calls: List<ScriptCall>,
    val assignments: Map<String, String>,
    val assignedValues: Map<String, ScriptAssignment>,
)

private val assignmentOperators = setOf("=", "+=", "-=", "*=", "/=", "%=")
private val pluginModifiers = setOf("version", "apply")
private val ignoredNames = setOf("this", "super", "it")
private val unknownRange = TextRange(1, 1, 1, 1)
private val typeName = Regex("""(?:[a-z]\w*\.)*[A-Z]\w*(?:\.class)?""")

private sealed interface Item {
    class Expr(val expression: Expression) : Item

    class Control(val keyword: String, val statement: Statement) : Item
}

private fun itemsOf(statement: Statement): List<Item> = when (statement) {
    is ExpressionStatement -> listOf(Item.Expr(statement.expression))
    is BlockStatement -> statement.statements.flatMap(::itemsOf)
    is IfStatement -> controlled("if", statement, listOf(statement.ifBlock, statement.elseBlock))
    is LoopingStatement -> controlled(loopKeyword(statement), statement, listOf(statement.loopBlock))
    is TryCatchStatement -> controlled("try", statement, tryBranches(statement))
    is SwitchStatement -> controlled("when", statement, switchBranches(statement))
    is ReturnStatement, is ThrowStatement -> exitItems(statement)
    is EmptyStatement -> emptyList()
    else -> listOf(Item.Control("unknown", statement))
}

private fun exitItems(statement: Statement): List<Item> = if (statement is ReturnStatement) {
    listOf(Item.Expr(statement.expression), Item.Control("return", statement))
} else {
    listOf(Item.Control("throw", statement))
}

private fun declarationCall(
    declaration: DeclarationExpression,
    arguments: GroovyArguments,
    source: SourceText,
): ScriptCall {
    val range = source.range(declaration) ?: unknownRange
    val value = ScriptAssignment(arguments.argument(null, declaration.rightExpression), range)
    val assigned = mapOf(arguments.textOf(declaration.leftExpression) to value)
    return ScriptCall("declaration", null, emptyList(), emptyList(), emptyMap(), range, assignedValues = assigned)
}

private fun markerOf(control: Item.Control, source: SourceText) = ScriptCall(
    name = control.keyword,
    receiver = null,
    arguments = emptyList(),
    body = emptyList(),
    assignments = emptyMap(),
    range = source.range(control.statement) ?: unknownRange,
)

private fun unknownCall(expression: Expression, source: SourceText) =
    ScriptCall("unknown", null, emptyList(), emptyList(), emptyMap(), source.range(expression) ?: unknownRange)

private fun controlled(keyword: String, statement: Statement, branches: List<Statement>): List<Item> =
    listOf<Item>(Item.Control(keyword, statement)) + branches.flatMap(::itemsOf)

private fun loopKeyword(statement: LoopingStatement): String = when (statement) {
    is ForStatement -> "for"
    is DoWhileStatement -> "do"
    else -> "while"
}

private fun tryBranches(statement: TryCatchStatement): List<Statement> =
    listOf(statement.tryStatement, statement.finallyStatement) + statement.catchStatements.map { it.code }

private fun switchBranches(statement: SwitchStatement): List<Statement> =
    statement.caseStatements.map { it.code } + statement.defaultStatement

/**
 * Turns the statements of a script or of a closure into an [OutlineBody], with the encoding of the Kotlin outliner:
 * a plain assignment inside a closure is an assignment of the enclosing call, every other assignment statement is a
 * call named by its operator, plugin modifiers (`id 'x' version '1' apply false`) are assignments of the call, and
 * calls in conditionals and loops are listed flat, each such statement announced before its calls by an empty call
 * named by its keyword (`if`, `for`, `while`, `do`, `try`, `when` for `switch`) with the range of the statement. A
 * call named by a string template that creates an element of a given type, `"$name"(MavenPublication) { }`, is a call
 * named by the template as written.
 */
internal class GroovyStatements(private val source: SourceText) {
    private val arguments = GroovyArguments(source)

    fun read(statements: List<Statement>, nested: Boolean): OutlineBody {
        val calls = mutableListOf<ScriptCall>()
        val assignments = linkedMapOf<String, String>()
        val values = linkedMapOf<String, ScriptAssignment>()
        statements.flatMap(::itemsOf).forEach { item ->
            val expression = (item as? Item.Expr)?.expression
            val assignment = (expression as? BinaryExpression)?.takeIf(::isAssignment)
            when {
                item is Item.Control -> calls += markerOf(item, source)

                assignment != null && nested && assignment.operation.text == "=" -> {
                    val name = arguments.textOf(assignment.leftExpression)
                    assignments[name] = arguments.textOf(assignment.rightExpression)
                    values[name] = ScriptAssignment(
                        arguments.argument(null, assignment.rightExpression),
                        rangeOf(assignment),
                    )
                }

                expression != null -> calls += callsOf(expression, assignment, nested)
            }
        }
        return OutlineBody(calls, assignments, values)
    }

    private fun callsOf(expression: Expression, assignment: BinaryExpression?, nested: Boolean): List<ScriptCall> {
        val call = when {
            expression is DeclarationExpression -> declarationCall(expression, arguments, source)
            assignment != null -> assignmentCall(assignment)
            expression is MethodCallExpression -> callOf(expression)
            expression is VariableExpression -> bareCall(expression)
            else -> null
        }
        return listOfNotNull(call ?: unknownCall(expression, source).takeIf { nested })
    }

    private fun isAssignment(expression: BinaryExpression) =
        expression !is DeclarationExpression && expression.operation.text in assignmentOperators

    private fun assignmentCall(assignment: BinaryExpression): ScriptCall {
        val value = assignment.rightExpression
        return ScriptCall(
            name = assignment.operation.text,
            receiver = arguments.textOf(assignment.leftExpression),
            arguments = listOf(arguments.argument(null, value)),
            body = emptyList(),
            assignments = emptyMap(),
            range = rangeOf(assignment),
        )
    }

    private fun bareCall(variable: VariableExpression): ScriptCall? {
        val range = rangeOf(variable)
        return ScriptCall(variable.name, null, emptyList(), emptyList(), emptyMap(), range)
            .takeIf { variable.name !in ignoredNames }
    }

    fun callOf(call: MethodCallExpression): ScriptCall? {
        val chain = generateSequence(call) { current ->
            (current.objectExpression as? MethodCallExpression)?.takeIf { current.methodAsString in pluginModifiers }
        }.toList()
        val base = plainCall(chain.last(), rangeOf(call)) ?: return null
        val modifiers = chain.dropLast(1).asReversed().mapNotNull(::modifierOf)
        return base.copy(assignments = base.assignments + modifiers)
    }

    private fun modifierOf(modifier: MethodCallExpression): Pair<String, String>? {
        val value = (modifier.arguments as? TupleExpression)?.let(arguments::valuesOf)?.firstOrNull()
        return modifier.methodAsString?.let { name -> value?.let { name to it.expression } }
    }

    private fun plainCall(call: MethodCallExpression, range: TextRange): ScriptCall? {
        val tuple = call.arguments as? TupleExpression
        val name = call.methodAsString ?: templateName(call, tuple) ?: return null
        val bodies = tuple?.let(arguments::closuresOf).orEmpty().map { read(listOf(it.code), nested = true) }
        return ScriptCall(
            name = name,
            receiver = receiverOf(call),
            arguments = tuple?.let(arguments::valuesOf).orEmpty(),
            body = bodies.flatMap { it.calls },
            assignments = bodies.fold(emptyMap()) { all, body -> all + body.assignments },
            range = range,
            assignedValues = bodies.fold(emptyMap()) { all, body -> all + body.assignedValues },
            hasLambda = bodies.isNotEmpty(),
        )
    }

    private fun templateName(call: MethodCallExpression, tuple: TupleExpression?): String? {
        val isTyped = tuple?.let(arguments::valuesOf).orEmpty().any { typeName.matches(it.expression.trim()) }
        return arguments.textOf(call.method).takeIf { isTyped }
    }

    private fun receiverOf(call: MethodCallExpression): String? {
        val target = call.objectExpression
        val isImplicit = call.isImplicitThis || (target is VariableExpression && target.isThisExpression)
        return if (isImplicit) null else arguments.textOf(target)
    }

    private fun rangeOf(node: Expression): TextRange = source.range(node) ?: unknownRange
}
