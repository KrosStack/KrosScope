package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

import kotlin.test.Test
import kotlin.test.assertEquals

private fun tablesOf(text: String): List<SqlTable> {
    val file = SqFileReader.read(text)
    return file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
}

private fun SqlTable.described() = columns.map { "${it.name}:${it.type.written}" }

class SqlStatementReadingTest {
    @Test
    fun `a comma between the type arguments of a Kotlin type does not end the column`() {
        val table = tablesOf("CREATE TABLE t (payload TEXT AS Map<String, String> NOT NULL, id INTEGER NOT NULL);")

        assertEquals(listOf("payload:Map<String, String>", "id:Long"), table.single().described())
    }

    @Test
    fun `a named primary key constraint makes its columns not null`() {
        val table = tablesOf("CREATE TABLE t (id INTEGER, CONSTRAINT pk PRIMARY KEY (id)) WITHOUT ROWID;")

        assertEquals(listOf("id:Long"), table.single().described())
    }

    @Test
    fun `a statement that begins with a common table expression has the kind of the statement after it`() {
        val kinds = listOf(
            "WITH d AS (SELECT id FROM t) DELETE FROM t WHERE id IN (SELECT id FROM d)" to SqKind.DELETE,
            "WITH d AS (SELECT id FROM t) UPDATE t SET id = 1 WHERE id IN (SELECT id FROM d)" to SqKind.UPDATE,
            "WITH d AS (SELECT id FROM t) INSERT INTO t SELECT id FROM d" to SqKind.INSERT,
            "WITH d AS (SELECT id FROM t) SELECT id FROM d" to SqKind.SELECT,
        )

        kinds.forEach { (text, kind) ->
            assertEquals(kind, SqFileReader.read("q:\n$text;").queries.single().kind, text)
        }
    }

    @Test
    fun `a common table expression named like a statement keyword does not set the kind`() {
        val text = "WITH replace AS (SELECT 1 AS x) SELECT x FROM replace"

        assertEquals(SqKind.SELECT, SqFileReader.read("q:\n$text;").queries.single().kind)
    }

    @Test
    fun `a statement that repeats the with keyword is of no known kind and does not fail the read`() {
        val statement = SqFileReader.read("q: WITH WITH;").statements.single()

        assertEquals(SqKind.OTHER, statement.kind)
    }
}
