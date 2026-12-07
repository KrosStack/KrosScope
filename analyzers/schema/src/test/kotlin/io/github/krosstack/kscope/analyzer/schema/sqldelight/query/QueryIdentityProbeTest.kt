package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals

class QueryIdentityProbeTest {
    @Test
    fun `using joins merge star columns once`() {
        assertEquals("projection id: Long, body: String?", shapeOf("SELECT * FROM t JOIN u USING(id)").resultText())
    }

    @Test
    fun `natural joins merge star columns once`() {
        assertEquals("projection id: Long, body: String?", shapeOf("SELECT * FROM t NATURAL JOIN u").resultText())
    }

    @Test
    fun `qualified stars keep every selected table column`() {
        val shape = shapeOf("SELECT t.*, u.* FROM t JOIN u USING(id)")

        assertEquals("projection id: Long, body: String?, id_: String", shape.resultText())
    }

    @Test
    fun `unmodelled outer merged stars have an unknown row shape`() {
        listOf("RIGHT", "FULL").forEach { join ->
            val shape = shapeOf("SELECT * FROM t $join JOIN u USING(id)")

            assertEquals("unknown", shape.resultText())
            assertEquals(true, shape.isGuess)
        }
    }

    @Test
    fun `a star with an unknown table never publishes a partial row shape`() {
        val shape = shapeOf("SELECT * FROM t JOIN missing USING(id)")

        assertEquals("unknown", shape.resultText())
        assertEquals(true, shape.isGuess)
    }

    @Test
    fun `an aliased single table still provides its complete row`() {
        assertEquals("row t", shapeOf("SELECT * FROM t AS r").resultText())
    }

    @Test
    fun `set branches retain CTE shadowing and heuristic certainty`() {
        val shape = shapeOf("WITH t AS (SELECT 'x' AS id) SELECT id FROM t UNION ALL SELECT 'y'")

        assertEquals("projection id: Any?", shape.resultText())
        assertEquals(true, shape.isGuess)
    }

    @Test
    fun `a CTE shadowing a physical table has no proven physical column type`() {
        val shape = shapeOf("WITH t AS (SELECT 'x' AS id) SELECT id FROM t")

        assertEquals("projection id: Any?", shape.resultText())
        assertEquals(true, shape.isGuess)
    }

    @Test
    fun `an explicit alias wins over another tables physical name`() {
        val shape = shapeOf("SELECT t.id FROM t AS r JOIN u AS t ON r.id = t.id")

        assertEquals("single String", shape.resultText())
        assertEquals(false, shape.isGuess)
    }

    @Test
    fun `primary key column identity ignores case`() {
        val file = SqFileReader.read("CREATE TABLE t(id INTEGER, PRIMARY KEY(ID)) WITHOUT ROWID; q: SELECT id FROM t;")
        val schema = SqlSchema(file.tables.mapNotNull { SqlTableReader.read(it, file.imports) })
        val shape = QueryAnalyzer(schema).shapeOf(file.queries.single())

        assertEquals("single Long", shape.resultText())
        assertEquals(false, shape.isGuess)
    }

    private fun shapeOf(query: String): QueryShape {
        val schema = "CREATE TABLE t(id INTEGER NOT NULL, body TEXT); CREATE TABLE u(id TEXT NOT NULL);"
        val file = SqFileReader.read("$schema\nq:\n$query;")
        val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
        return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
    }
}
