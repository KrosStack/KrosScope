package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** An item of the select list: `*`, `table.*` or an expression with an optional alias. */
internal class SelectColumn(
    val isStar: Boolean,
    val qualifier: String?,
    val expression: SqlExpression,
    val alias: String?,
)
