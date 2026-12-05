package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/**
 * A source in the `FROM` clause, a join or the target of a statement, with its alias.
 * A CTE or unsupported source is never physical; a derived source has an empty [name].
 * [isOptional] says that an outer join may leave its columns without a row.
 */
internal class TableRef(
    val name: String,
    val alias: String?,
    val isOptional: Boolean = false,
    val merge: ColumnMerge = ColumnMerge(),
    val isPhysical: Boolean = true,
) {
    fun isNamed(qualifier: String): Boolean = qualifier.equals(alias ?: name, ignoreCase = true)
}
