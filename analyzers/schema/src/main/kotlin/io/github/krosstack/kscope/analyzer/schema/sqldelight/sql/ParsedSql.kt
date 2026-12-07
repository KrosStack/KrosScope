package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/**
 * What the analysis needs to know about a statement after parsing: [tables] it names in `FROM` and joins, the [target]
 * it changes, the [selectList], the [insertColumns], and every table it [reads] or [writes].
 */
internal class ParsedSql(
    val tables: List<TableRef>,
    val target: TableRef?,
    val selectList: List<SelectColumn>,
    val insertColumns: List<String>?,
    val reads: List<String>,
) {
    val writes: List<String> get() = listOfNotNull(target?.name)
}
