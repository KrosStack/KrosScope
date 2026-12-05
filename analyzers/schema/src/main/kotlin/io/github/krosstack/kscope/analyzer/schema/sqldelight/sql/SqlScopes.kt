package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

import net.sf.jsqlparser.schema.Table
import net.sf.jsqlparser.statement.Statement
import net.sf.jsqlparser.statement.delete.Delete
import net.sf.jsqlparser.statement.insert.Insert
import net.sf.jsqlparser.statement.select.FromItem
import net.sf.jsqlparser.statement.select.Join
import net.sf.jsqlparser.statement.select.ParenthesedSelect
import net.sf.jsqlparser.statement.select.PlainSelect
import net.sf.jsqlparser.statement.select.Select
import net.sf.jsqlparser.statement.select.SetOperationList
import net.sf.jsqlparser.statement.update.Update

internal object SqlScopes {
    fun targetOf(statement: Statement): Table? = when (statement) {
        is Insert -> statement.table
        is Update -> statement.table
        is Delete -> statement.table
        else -> null
    }

    fun tablesOf(statement: Statement, inherited: Set<String> = emptySet()): List<TableRef> {
        val common = inherited + commonTablesOf(statement)
        return when (statement) {
            is PlainSelect -> joined(statement.fromItem, statement.joins.orEmpty(), common)

            is Update -> (listOf(statement.table) + statement.joins.orEmpty().mapNotNull { it.fromItem as? Table })
                .map { refOf(it, common = common) }

            is Insert, is Delete -> listOfNotNull(targetOf(statement)).map { refOf(it) }

            else -> emptyList()
        }
    }

    fun refOf(table: Table, isOptional: Boolean = false, common: Set<String> = emptySet()) = TableRef(
        name = table.name.unquoted(),
        alias = table.alias?.name?.unquoted(),
        isOptional = isOptional,
        isPhysical = !table.schemaName.isNullOrEmpty() || table.name.unquoted().lowercase() !in common,
    )

    fun commonTablesOf(statement: Statement): Set<String> {
        val items = when (statement) {
            is Select -> statement.withItemsList
            is Update -> statement.withItemsList
            is Insert -> statement.withItemsList
            is Delete -> statement.withItemsList
            else -> emptyList()
        }
        return items.orEmpty().map { it.alias.name.unquoted().lowercase() }.toSet()
    }

    fun selections(statement: Statement): List<Statement> = when (statement) {
        is PlainSelect -> listOf(statement)
        is SetOperationList -> statement.selects.flatMap { selections(it) }
        is ParenthesedSelect -> selections(statement.select)
        else -> listOf(statement)
    }

    private fun sourceOf(source: FromItem, common: Set<String>): TableRef = when (source) {
        is Table -> refOf(source, common = common)
        else -> TableRef(name = "", alias = source.alias?.name?.unquoted(), isPhysical = false)
    }

    private fun joined(from: FromItem?, joins: List<Join>, common: Set<String>): List<TableRef> =
        joins.fold(listOfNotNull(from).map { sourceOf(it, common) }) { tables, join ->
            val isEarlierOptional = join.isRight || join.isFull
            val earlier = tables.map {
                TableRef(it.name, it.alias, it.isOptional || isEarlierOptional, it.merge, it.isPhysical)
            }
            earlier + listOfNotNull(join.fromItem).map { joinedTable(it, join, common) }
        }

    private fun joinedTable(source: FromItem, join: Join, common: Set<String>): TableRef {
        val reference = sourceOf(source, common)
        val names = join.usingColumns.orEmpty().map { it.columnName.unquoted().lowercase() }.toSet()
        val isMerged = join.isNatural || names.isNotEmpty()
        val merge = ColumnMerge(names, join.isNatural, isUncertain = (join.isRight || join.isFull) && isMerged)
        return TableRef(reference.name, reference.alias, join.isLeft || join.isFull, merge, reference.isPhysical)
    }
}
