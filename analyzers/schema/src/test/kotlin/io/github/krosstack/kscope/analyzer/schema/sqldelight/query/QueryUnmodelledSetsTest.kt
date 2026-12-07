package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals

class QueryUnmodelledSetsTest {
    @Test
    fun `an unmodelled branch makes a literal scalar heuristic`() {
        assertShape("SELECT 1 AS id UNION ALL VALUES (NULL)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `an unmodelled branch preserves every supported projection column`() {
        assertShape(
            "SELECT id, body FROM t UNION ALL VALUES (NULL, NULL)",
            "projection id: Any?, body: Any?",
            isGuess = true,
        )
    }

    @Test
    fun `a multirow values branch remains unmodelled even when its first row is non-null`() {
        assertShape("SELECT id FROM t UNION ALL VALUES (1), (NULL)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `an unmodelled intersect branch cannot establish an exact scalar`() {
        assertShape("SELECT id FROM t INTERSECT VALUES (1)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `an unmodelled except branch cannot establish an exact scalar`() {
        assertShape("SELECT id FROM t EXCEPT VALUES (1)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `a set with no modelled branches remains unknown`() {
        assertShape("VALUES (NULL) UNION ALL VALUES (1)", "unknown", isGuess = true)
        assertShape("VALUES (1), (2)", "unknown", isGuess = true)
    }

    @Test
    fun `fully resolved nullable select branches remain heuristic`() {
        assertShape("SELECT body FROM t UNION ALL SELECT body FROM t", "projection body: String?", isGuess = true)
    }

    @Test
    fun `fully resolved null select branches remain heuristic`() {
        assertShape("SELECT id FROM t UNION ALL SELECT NULL", "projection id: Long?", isGuess = true)
    }

    private fun assertShape(query: String, result: String, isGuess: Boolean) {
        val shape = shapeOf(query)
        assertEquals(result, shape.resultText(), query)
        assertEquals(isGuess, shape.isGuess, query)
    }

    private fun shapeOf(query: String): QueryShape {
        val file = SqFileReader.read("CREATE TABLE t (id INTEGER NOT NULL, body TEXT);\nq:\n$query;")
        val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
        return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
    }
}
