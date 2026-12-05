package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** Where a bind argument is used: [column] is the column it is compared with or assigned to, if there is one. */
internal class BindContext(val use: BindUse, val qualifier: String?, val column: String?)
