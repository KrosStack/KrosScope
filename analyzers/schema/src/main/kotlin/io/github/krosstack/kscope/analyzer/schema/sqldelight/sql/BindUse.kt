package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

internal enum class BindUse {
    /** One value compared with or assigned to a column. */
    VALUE,

    /** A collection of values that a column is `IN`. */
    COLLECTION,

    /** A row count or offset of `LIMIT`. */
    COUNT,

    /** A whole row, as in `INSERT INTO t VALUES ?`. */
    ROW,
}
