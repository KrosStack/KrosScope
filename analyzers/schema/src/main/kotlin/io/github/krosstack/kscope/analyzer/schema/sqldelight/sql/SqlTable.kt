package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

import io.github.krosstack.kscope.analyzer.schema.Span

internal class SqlTable(val name: String, val columns: List<SqlColumn>, val declaration: Span, val nameSpan: Span) {
    fun column(columnName: String): SqlColumn? = columns.firstOrNull { it.name.equals(columnName, ignoreCase = true) }
}
