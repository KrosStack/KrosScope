package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.reading

import net.sf.jsqlparser.schema.Table
import net.sf.jsqlparser.util.TablesNamesFinder

internal class ReadTables(private val target: Table?) : TablesNamesFinder<Unit>() {
    override fun <S> visit(table: Table, context: S): Unit? =
        if (table === target) null else super.visit(table, context)
}
