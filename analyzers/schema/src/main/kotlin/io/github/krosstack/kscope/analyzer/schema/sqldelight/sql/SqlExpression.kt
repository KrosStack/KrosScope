package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** The parts of an expression that give a result column its type. */
internal sealed interface SqlExpression {
    class ColumnReference(val qualifier: String?, val name: String) : SqlExpression

    class Call(val function: String, val arguments: List<SqlExpression>) : SqlExpression

    class Literal(val kotlinType: String) : SqlExpression

    class Cast(val sqlType: String) : SqlExpression

    /** The expressions that the branches of a set operation give for one column. */
    class Alternatives(val branches: List<Branch>) : SqlExpression {
        class Branch(val expression: SqlExpression, val tables: List<TableRef>)
    }

    data object NullLiteral : SqlExpression

    data object Other : SqlExpression
}
