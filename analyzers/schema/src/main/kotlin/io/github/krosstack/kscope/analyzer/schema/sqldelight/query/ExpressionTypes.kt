package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ColumnType
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlExpression
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.types.SqlTypes

private val long = ColumnType("Long", false, false)
private val double = ColumnType("Double", false, false)
private val string = ColumnType("String", false, false)
private val unknown = ColumnType("Any", true, true)

/**
 * The Kotlin type of an expression of a select list, as far as it can be told. A function of SQLite that yields null
 * for a null argument is nullable when an argument is, and the branches of a set operation are nullable when one is.
 */
internal class ExpressionTypes(private val scope: QueryScope) {
    fun of(expression: SqlExpression): ColumnType = when (expression) {
        is SqlExpression.ColumnReference -> scope.resultType(expression.qualifier, expression.name) ?: unknown
        is SqlExpression.Literal -> ColumnType(expression.kotlinType, false, false)
        is SqlExpression.Cast -> SqlTypes.kotlinTypeOf(expression.sqlType, true)
        is SqlExpression.Call -> callType(expression)
        is SqlExpression.Alternatives -> heuristicAlternativesType(expression.branches)
        SqlExpression.NullLiteral, SqlExpression.Other -> unknown
    }

    private fun heuristicAlternativesType(branches: List<SqlExpression.Alternatives.Branch>): ColumnType {
        val typed = branches.filterNot { it.expression === SqlExpression.NullLiteral }.map { branch ->
            ExpressionTypes(scope.forTables(branch.tables)).of(branch.expression)
        }
        val base = typed.map { it.base }.distinct().singleOrNull() ?: return unknown
        val isNullable = typed.size < branches.size || typed.any { it.isNullable }
        return ColumnType(base, isNullable, isGuess = true)
    }

    private fun callType(call: SqlExpression.Call): ColumnType {
        val arguments = call.arguments.map(::of)
        val argument = arguments.firstOrNull()
        val hasNullableArgument = arguments.any { it.isNullable }
        return when (call.function) {
            "COUNT", "RANDOM", "LAST_INSERT_ROWID", "CHANGES", "TOTAL_CHANGES" -> long

            "LENGTH", "INSTR" -> long.nullableIf(hasNullableArgument).dependingOn(arguments)

            "MAX", "MIN", "SUM" -> (argument?.nullable() ?: unknown).dependingOn(arguments)

            "AVG" -> double.nullable()

            "TOTAL" -> double

            "LOWER", "UPPER", "TRIM", "LTRIM", "RTRIM", "SUBSTR", "REPLACE" ->
                string.nullableIf(hasNullableArgument).dependingOn(arguments)

            "HEX" -> string

            else -> unknown
        }
    }

    private fun ColumnType.dependingOn(arguments: List<ColumnType>): ColumnType =
        ColumnType(base, isNullable, isGuess || arguments.any { it.isGuess })

    private fun ColumnType.nullableIf(condition: Boolean): ColumnType = if (condition) nullable() else this
}
