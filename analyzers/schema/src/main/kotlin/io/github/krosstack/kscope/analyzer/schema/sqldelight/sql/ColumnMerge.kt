package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

internal class ColumnMerge(
    val names: Set<String> = emptySet(),
    val isNatural: Boolean = false,
    val isUncertain: Boolean = false,
)
