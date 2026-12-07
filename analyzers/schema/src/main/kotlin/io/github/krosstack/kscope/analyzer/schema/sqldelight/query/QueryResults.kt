package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ParsedSql
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SelectColumn
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqKind
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlExpression

private const val UNNAMED = "expr"

/**
 * What the function of a query returns. `SELECT *` from one table is a row of it; one column that cannot be null is
 * its type; anything else is a projection class with a property for each selected column.
 */
internal class QueryResults(private val scope: QueryScope) {
    private val types = ExpressionTypes(scope)

    fun of(kind: SqKind, parsed: ParsedSql?): QueryResult = when {
        kind != SqKind.SELECT -> QueryResult.Mutation
        parsed == null || parsed.selectList.isEmpty() -> QueryResult.Unknown
        else -> select(parsed.selectList)
    }

    private fun select(items: List<SelectColumn>): QueryResult {
        val only = items.singleOrNull()
        val oneTable = only?.takeIf { it.isStar }?.let { scope.tableFor(it.qualifier ?: onlyTableName()) }
            ?.takeUnless { it.reference.isOptional }
        val scalar = only?.takeUnless { it.isStar }?.let { types.of(it.expression) }?.takeUnless { it.isNullable }
        return when {
            oneTable != null -> oneTable.table?.let { QueryResult.RowOfTable(it) } ?: QueryResult.Unknown
            scalar != null -> QueryResult.Single(scalar)
            else -> projection(items)
        }
    }

    private fun onlyTableName(): String? = scope.tables.singleOrNull()?.reference?.let { it.alias ?: it.name }

    private fun projection(items: List<SelectColumn>): QueryResult {
        if (items.any(::isUnknownStar)) return QueryResult.Unknown
        val columns = items.flatMap(::columnsOf)
        return if (columns.isEmpty()) QueryResult.Unknown else QueryResult.Projection(withUniqueNames(columns))
    }

    private fun isUnknownStar(item: SelectColumn): Boolean = when {
        !item.isStar -> false
        item.qualifier != null -> scope.tableFor(item.qualifier)?.table == null
        else -> scope.hasUnknownTable || scope.tables.any { it.reference.merge.isUncertain }
    }

    private fun columnsOf(item: SelectColumn): List<ResultColumn> = when {
        !item.isStar -> listOf(ResultColumn(nameOf(item), types.of(item.expression)))
        item.qualifier != null -> tableColumns(scope.tableFor(item.qualifier))
        else -> mergedColumns()
    }

    private fun mergedColumns(): List<ResultColumn> = scope.tables.fold(emptyList()) { earlier, entry ->
        val merge = entry.reference.merge
        val names = if (merge.isNatural) earlier.map { it.name.lowercase() }.toSet() else merge.names
        earlier + tableColumns(entry).filterNot { it.name.lowercase() in names }
    }

    private fun tableColumns(entry: ScopeTable?): List<ResultColumn> = entry?.let { scoped ->
        scoped.table?.columns.orEmpty().map { ResultColumn(it.name, scoped.resultTypeOf(it)) }
    }.orEmpty()

    private fun nameOf(item: SelectColumn): String =
        item.alias ?: (item.expression as? SqlExpression.ColumnReference)?.name ?: UNNAMED

    private fun withUniqueNames(columns: List<ResultColumn>): List<ResultColumn> {
        val used = mutableSetOf<String>()
        return columns.map { column ->
            ResultColumn(generateSequence(column.name) { "${it}_" }.first { used.add(it) }, column.type)
        }
    }
}
