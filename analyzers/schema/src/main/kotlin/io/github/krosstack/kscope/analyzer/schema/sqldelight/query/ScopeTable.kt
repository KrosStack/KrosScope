package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ColumnType
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlColumn
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTable
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.TableRef

internal class ScopeTable(val reference: TableRef, val table: SqlTable?) {
    fun resultTypeOf(column: SqlColumn): ColumnType = if (reference.isOptional) column.type.nullable() else column.type
}
