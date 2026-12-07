package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.reading.ReadTables
import net.sf.jsqlparser.JSQLParserException
import net.sf.jsqlparser.expression.CastExpression
import net.sf.jsqlparser.expression.DoubleValue
import net.sf.jsqlparser.expression.Expression
import net.sf.jsqlparser.expression.Function
import net.sf.jsqlparser.expression.LongValue
import net.sf.jsqlparser.expression.NullValue
import net.sf.jsqlparser.expression.StringValue
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList
import net.sf.jsqlparser.parser.CCJSqlParserUtil
import net.sf.jsqlparser.schema.Column
import net.sf.jsqlparser.statement.Statement
import net.sf.jsqlparser.statement.insert.Insert
import net.sf.jsqlparser.statement.select.AllColumns
import net.sf.jsqlparser.statement.select.AllTableColumns
import net.sf.jsqlparser.statement.select.PlainSelect
import net.sf.jsqlparser.statement.select.SelectItem

/**
 * The SQL parser library in use, JSqlParser, behind a small model. SQLDelight statements are normalised first, because
 * the library does not know the conflict clauses of SQLite's `INSERT` and `UPDATE`.
 */
internal object SqlParsing {
    /** Null when the library cannot parse the statement. */
    fun parse(text: String): ParsedSql? {
        val statement = try {
            CCJSqlParserUtil.parse(SqlNormalisation.of(text))
        } catch (_: JSQLParserException) {
            return null
        }
        return ParsedSql(
            tables = SqlScopes.tablesOf(statement),
            target = SqlScopes.targetOf(statement)?.let { SqlScopes.refOf(it) },
            selectList = selectList(statement),
            insertColumns = (statement as? Insert)?.columns?.map { it.columnName.unquoted() },
            reads = ReadTables(SqlScopes.targetOf(statement)).getTables(statement)
                .map { it.substringAfterLast('.').unquoted() }.sorted(),
        )
    }

    private fun selectList(statement: Statement): List<SelectColumn> {
        val selections = SqlScopes.selections(statement)
        val lists = selections.map { select ->
            (select as? PlainSelect)?.selectItems?.map(::columnOf)
        }
        val first = lists.firstOrNull { it != null }.orEmpty()
        val hasAlignedColumns = lists.all { columns ->
            columns == null || (columns.size == first.size && columns.none(SelectColumn::isStar))
        }
        return when {
            lists.size < 2 -> first

            hasAlignedColumns -> first.indices.map { index ->
                val branches = selections.zip(lists) { selection, columns ->
                    val expression = columns?.get(index)?.expression ?: SqlExpression.Other
                    val tables = SqlScopes.tablesOf(selection, SqlScopes.commonTablesOf(statement))
                    SqlExpression.Alternatives.Branch(expression, tables)
                }
                SelectColumn(false, null, SqlExpression.Alternatives(branches), impliedNameOf(first[index]))
            }

            else -> first.map { if (it.isStar) it else SelectColumn(false, null, SqlExpression.Other, it.alias) }
        }
    }

    private fun impliedNameOf(column: SelectColumn): String? =
        column.alias ?: (column.expression as? SqlExpression.ColumnReference)?.name

    private fun columnOf(item: SelectItem<*>): SelectColumn = when (val expression = item.expression) {
        is AllTableColumns -> SelectColumn(true, expression.table.name.unquoted(), SqlExpression.Other, null)
        is AllColumns -> SelectColumn(true, null, SqlExpression.Other, null)
        else -> SelectColumn(false, null, expressionOf(expression), item.alias?.name?.unquoted())
    }

    private fun expressionOf(expression: Expression): SqlExpression = literalOf(expression) ?: when (expression) {
        is Column ->
            SqlExpression.ColumnReference(expression.table?.name?.unquoted(), expression.columnName.unquoted())

        is Function -> SqlExpression.Call(
            expression.name.uppercase(),
            expression.parameters?.map(::expressionOf).orEmpty(),
        )

        is CastExpression ->
            SqlExpression.Cast(expression.colDataType?.dataType.orEmpty())

        is ParenthesedExpressionList<*> -> expression.singleOrNull()?.let(::expressionOf) ?: SqlExpression.Other

        else -> SqlExpression.Other
    }

    private fun literalOf(expression: Expression): SqlExpression? = when (expression) {
        is NullValue -> SqlExpression.NullLiteral
        is LongValue -> SqlExpression.Literal("Long")
        is DoubleValue -> SqlExpression.Literal("Double")
        is StringValue -> SqlExpression.Literal("String")
        else -> null
    }
}

internal fun String.unquoted(): String = removeSurrounding("\"").removeSurrounding("`").removeSurrounding("[", "]")
