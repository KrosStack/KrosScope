package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals

class QueryPlainCompatibilityTest {
    @Test
    fun `plain statements retain their original types and certainty`() {
        val cases = listOf(
            "SELECT r.id FROM t r" to ("single Long" to false),
            "SELECT t.id FROM t r" to ("projection id: Any?" to true),
            "SELECT main.r.id FROM t r" to ("single Long" to false),
            "SELECT main.t.id FROM main.t" to ("single Long" to false),
            "SELECT aux.t.id FROM main.t" to ("single Long" to false),
            "SELECT id FROM t JOIN u USING(id)" to ("single Long" to false),
            "SELECT * FROM t JOIN u USING(id)" to ("projection id: Long, body: String?" to false),
            "WITH t AS (SELECT 'x' AS id) SELECT id FROM t" to ("projection id: Any?" to true),
            "WITH c AS (SELECT id FROM t) SELECT id FROM c" to ("projection id: Any?" to true),
            "SELECT 1 FROM missing" to ("single Long" to true),
            "SELECT id FROM missing" to ("projection id: Any?" to true),
            "SELECT 1 FROM (SELECT id FROM t) s" to ("single Long" to true),
            "SELECT s.id FROM (SELECT id FROM t) s" to ("projection id: Any?" to true),
            "SELECT count(s.id) FROM (SELECT id FROM t) s" to ("single Long" to true),
            "SELECT absent.t.id FROM absent.t" to ("unknown" to true),
        )

        val actual = cases.map { (query, _) ->
            val shape = shapeOf(query)
            query to (shape.resultText() to shape.isGuess)
        }
        assertEquals(cases, actual)
    }

    private fun shapeOf(query: String): QueryShape {
        val schema = "CREATE TABLE t (id INTEGER NOT NULL, body TEXT); CREATE TABLE u (id TEXT NOT NULL);"
        val file = SqFileReader.read("$schema\nq:\n$query;")
        val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
        return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
    }
}
