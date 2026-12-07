package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** The Kotlin type of a column. [base] has no nullability mark; [isGuess] marks uncertain type or nullability. */
internal class ColumnType(val base: String, val isNullable: Boolean, val isGuess: Boolean) {
    val written: String get() = if (isNullable) "$base?" else base

    fun nullable() = ColumnType(base, true, isGuess)
}
