package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** The tables of the `.sq` files of a database, by name regardless of case, as SQLite compares names. */
internal class SqlSchema(tables: List<SqlTable>) {
    val tables: List<SqlTable> = tables.distinctBy { it.name.lowercase() }
    private val byName = this.tables.associateBy { it.name.lowercase() }

    fun table(name: String): SqlTable? = byName[name.lowercase()]
}
