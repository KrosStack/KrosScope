package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

import io.github.krosstack.kscope.analyzer.schema.Span

internal class SqlColumn(
    val name: String,
    val sqlType: String,
    val type: ColumnType,
    val declaration: Span,
    val nameSpan: Span,
)
