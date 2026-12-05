package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ColumnType
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ParsedSql
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlColumn
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.TableRef

/** The tables a statement can see, and how a column name written in it finds its column. */
internal class QueryScope private constructor(references: List<TableRef>, private val schema: SqlSchema) {
    val tables: List<ScopeTable> = references.map { reference ->
        ScopeTable(reference, if (reference.isPhysical) schema.table(reference.name) else null)
    }

    val hasUnknownTable: Boolean get() = tables.any { it.table == null }

    constructor(parsed: ParsedSql?, schema: SqlSchema) : this(parsed?.tables.orEmpty(), schema)

    fun forTables(tables: List<TableRef>): QueryScope = QueryScope(tables, schema)

    fun tableFor(qualifier: String?): ScopeTable? =
        if (qualifier == null) tables.singleOrNull() else tables.singleOrNull { it.reference.isNamed(qualifier) }

    fun column(qualifier: String?, name: String): SqlColumn? =
        candidates(qualifier).firstNotNullOfOrNull { it.table?.column(name) }

    fun resultType(qualifier: String?, name: String): ColumnType? =
        candidates(qualifier).firstNotNullOfOrNull { entry -> entry.table?.column(name)?.let(entry::resultTypeOf) }

    private fun candidates(qualifier: String?): List<ScopeTable> = when {
        qualifier != null -> listOfNotNull(tableFor(qualifier))
        hasUnknownTable -> emptyList()
        else -> tables
    }
}
